package com.steampick.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.steampick.dto.GameDTO;
import com.steampick.util.AppConfig;
import com.steampick.util.HttpApiUtil;
import com.steampick.util.HttpApiUtil.ApiException;

// 예산 맞춤 묶음 추천
//  "이 예산으로 최대 N개를 산다면, 평점 합이 가장 높은 조합은?"
//  → 0/1 배낭 문제(Knapsack)를 동적 계획법(DP)으로 푼다
//
//  - 후보: 예산 안에서 살 수 있는 스팀 할인 게임 중 메타크리틱 높은 순 60개 (CheapShark 1회 호출)
//  - 점수: 메타크리틱 점수, 없으면 스팀 긍정 평가 비율(평가 500개 이상일 때만). 70점 미만은 제외
//  - 무게: 원화 환산가 (100원 단위로 올림해서 총액이 예산을 절대 넘지 않게 함)
public class BundleService {
    public static final int MAX_BUDGET = 500_000;   // 묶음 추천 예산 상한 50만 원
    private static final int UNIT = 100;             // DP 가격 단위 (원)
    private static final int CANDIDATES = 60;        // CheapShark pageSize 최대값
    private static final int MIN_SCORE = 70;
    private static final int MIN_STEAM_REVIEWS = 500;

    public Map<String, Object> recommend(String budgetStr, String countStr) throws ServiceException {
        Integer budget = GameService.parseBudget(budgetStr);
        if (budget == null) throw new ServiceException(400, "예산을 입력하세요.");
        if (budget > MAX_BUDGET) throw new ServiceException(400, "묶음 추천 예산은 500,000원 이하로 입력하세요.");
        int maxGames = 3;
        if (countStr != null && !countStr.isBlank()) {
            try {
                maxGames = Integer.parseInt(countStr.trim());
            } catch (NumberFormatException e) {
                maxGames = -1;
            }
            if (maxGames < 2 || maxGames > 5) throw new ServiceException(400, "게임 수는 2~5개 중에서 선택하세요.");
        }

        BigDecimal rate = AppConfig.exchangeRate();
        BigDecimal usd = BigDecimal.valueOf(budget).divide(rate, 4, RoundingMode.DOWN);
        if (usd.compareTo(BigDecimal.ONE) < 0) {
            throw new ServiceException(400, "예산이 너무 적습니다. " + rate.setScale(0, RoundingMode.DOWN) + "원 이상 입력하세요.");
        }

        List<GameDTO> candidates = loadCandidates(budget, usd.setScale(0, RoundingMode.CEILING).intValue(), rate);
        List<GameDTO> best = knapsack(candidates, budget, maxGames);
        List<GameDTO> greedy = greedy(candidates, budget, maxGames);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", best);
        data.put("budgetKrw", budget);
        data.put("totalKrw", sumPrice(best));
        data.put("remainingKrw", budget - sumPrice(best));
        data.put("maxGames", maxGames);
        data.put("avgScore", avgScore(best));
        // 비교용: 점수 높은 순으로 들어가는 것부터 담는 단순한 방법(그리디)의 결과
        data.put("greedyAvgScore", avgScore(greedy));
        data.put("greedyCount", greedy.size());
        data.put("candidateCount", candidates.size());
        data.put("exchangeRate", rate.intValue());
        return data;
    }

    // ===================== 후보 수집 =====================

    private List<GameDTO> loadCandidates(int budget, int upperPriceUsd, BigDecimal rate) throws ServiceException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("storeID", AppConfig.cheapSharkStoreId());
        params.put("onSale", "1");
        params.put("upperPrice", String.valueOf(upperPriceUsd));
        params.put("sortBy", "Metacritic");
        params.put("pageSize", String.valueOf(CANDIDATES));

        JsonArray arr;
        try {
            // 메타크리틱 정렬 + 60개 요청은 CheapShark 쪽 캐시가 없을 때 3~6초 걸리므로 응답 대기를 길게 잡는다
            String body = HttpApiUtil.get(AppConfig.cheapSharkBaseUrl() + "/deals?" + HttpApiUtil.query(params),
                    AppConfig.getInt("http.bundle-read-timeout", 15000)).getBody();
            arr = JsonParser.parseString(body).getAsJsonArray();
        } catch (ApiException e) {
            throw new ServiceException(502, e.isTooManyRequests()
                    ? "가격 정보 요청이 많습니다. 잠시 후 다시 시도해 주세요."
                    : "추천 후보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } catch (JsonParseException | IllegalStateException e) {
            throw new ServiceException(502, "추천 후보 응답을 해석하지 못했습니다.");
        }

        List<GameDTO> list = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            GameDTO g = GameService.fromCheapSharkDeal(el.getAsJsonObject());
            if (g == null || !seen.add(g.getSteamAppId())) continue;   // 같은 게임 중복 제거
            GameService.fillEstimates(g, rate);
            Integer price = g.getEstimatedPriceKrw();
            Integer score = qualityScore(g);
            if (price == null || price <= 0 || price > budget || score == null || score < MIN_SCORE) continue;
            g.setQualityScore(score);
            list.add(g);
        }
        return list;
    }

    private Integer qualityScore(GameDTO g) {
        if (g.getMetacriticScore() != null && g.getMetacriticScore() > 0) return g.getMetacriticScore();
        if (g.getSteamRatingPercent() != null && g.getSteamRatingCount() != null
                && g.getSteamRatingCount() >= MIN_STEAM_REVIEWS) {
            return g.getSteamRatingPercent();
        }
        return null;
    }

    // ===================== 0/1 배낭 문제 (DP) =====================

    // dp[k][w] = 게임을 최대 k개, 가격 합 w 단위(100원) 이하로 골랐을 때 얻을 수 있는 최대 점수 합
    // 게임 하나씩 보면서 "담는다 / 안 담는다" 중 더 좋은 쪽을 기록 (각 게임은 한 번만 담을 수 있으므로 w, k 를 큰 쪽부터 갱신)
    static List<GameDTO> knapsack(List<GameDTO> items, int budget, int maxGames) {
        int n = items.size();
        int capacity = budget / UNIT;
        int[] cost = new int[n];
        for (int i = 0; i < n; i++) {
            cost[i] = (items.get(i).getEstimatedPriceKrw() + UNIT - 1) / UNIT;   // 100원 단위 올림
        }

        int[][] dp = new int[maxGames + 1][capacity + 1];
        boolean[][][] take = new boolean[n][maxGames + 1][capacity + 1];   // 경로 복원용

        for (int i = 0; i < n; i++) {
            int c = cost[i];
            int s = items.get(i).getQualityScore();
            for (int k = maxGames; k >= 1; k--) {
                for (int w = capacity; w >= c; w--) {
                    int withItem = dp[k - 1][w - c] + s;
                    if (withItem > dp[k][w]) {
                        dp[k][w] = withItem;
                        take[i][k][w] = true;
                    }
                }
            }
        }

        // 뒤에서부터 따라가며 어떤 게임을 담았는지 복원
        List<GameDTO> chosen = new ArrayList<>();
        int k = maxGames;
        int w = capacity;
        for (int i = n - 1; i >= 0 && k > 0; i--) {
            if (take[i][k][w]) {
                chosen.add(items.get(i));
                w -= cost[i];
                k--;
            }
        }
        chosen.sort(Comparator.comparing(GameDTO::getQualityScore).reversed());
        return chosen;
    }

    // 비교용 그리디: 점수 높은 게임부터 예산에 들어가면 담는다
    static List<GameDTO> greedy(List<GameDTO> items, int budget, int maxGames) {
        List<GameDTO> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparing(GameDTO::getQualityScore).reversed());
        List<GameDTO> chosen = new ArrayList<>();
        int left = budget;
        for (GameDTO g : sorted) {
            if (chosen.size() >= maxGames) break;
            if (g.getEstimatedPriceKrw() <= left) {
                chosen.add(g);
                left -= g.getEstimatedPriceKrw();
            }
        }
        return chosen;
    }

    private static int sumPrice(List<GameDTO> list) {
        int sum = 0;
        for (GameDTO g : list) sum += g.getEstimatedPriceKrw();
        return sum;
    }

    private static BigDecimal avgScore(List<GameDTO> list) {
        if (list.isEmpty()) return null;
        int sum = 0;
        for (GameDTO g : list) sum += g.getQualityScore();
        return BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(list.size()), 1, RoundingMode.HALF_UP);
    }
}
