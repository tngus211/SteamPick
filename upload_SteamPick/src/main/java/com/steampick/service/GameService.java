package com.steampick.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.steampick.dao.GameDAO;
import com.steampick.dto.GameDTO;
import com.steampick.util.AppConfig;
import com.steampick.util.HttpApiUtil;
import com.steampick.util.HttpApiUtil.ApiException;
import com.steampick.util.HttpApiUtil.ApiResponse;

// CheapShark(목록·검색·USD 가격) + Steam Store(원화 가격·장르·설명) 호출 조합
public class GameService {
    public static final int PAGE_SIZE = 24;
    public static final int MAX_PAGES = 10;                  // 목록은 최대 10페이지(240개)까지
    private static final int MAX_BUDGET = 10_000_000;         // 예산 상한 1천만 원 (메인·찜 목록 공통)
    private static final int MAX_SCREENSHOTS = 6;

    // 화면 정렬 값 -> CheapShark sortBy 값
    public static final Map<String, String> SORTS = new LinkedHashMap<>();
    static {
        SORTS.put("savings", "Savings");          // 할인율 높은 순
        SORTS.put("price", "Price");              // 가격 낮은 순
        SORTS.put("metacritic", "Metacritic");    // 메타크리틱 높은 순
        SORTS.put("rating", "Deal Rating");       // 추천순
    }

    private final GameDAO gameDAO = new GameDAO();

    // 상세 조회 결과 (게임 + 안내 문구)
    public static class Detail {
        public final GameDTO game;
        public final String notice;

        Detail(GameDTO game, String notice) {
            this.game = game;
            this.notice = notice;
        }
    }

    // ===================== 목록 / 검색 =====================

    public Map<String, Object> listDeals(String budgetStr, String sort, String pageStr, String q) throws ServiceException {
        BigDecimal rate = AppConfig.exchangeRate();
        Integer budgetKrw = parseBudget(budgetStr);   // null 이면 예산 제한 없음
        BigDecimal budget = budgetKrw == null ? null : BigDecimal.valueOf(budgetKrw);
        int page = parsePage(pageStr);
        String sortKey = SORTS.containsKey(sort) ? sort : "savings";
        String keyword = q == null ? "" : q.trim();
        if (keyword.length() > 100) keyword = keyword.substring(0, 100);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("storeID", AppConfig.cheapSharkStoreId());
        params.put("pageNumber", String.valueOf(page));
        params.put("pageSize", String.valueOf(PAGE_SIZE));
        params.put("sortBy", SORTS.get(sortKey));

        Integer upperPrice = null;
        if (budget != null) {
            // 원화 -> 달러 환산 (예: 20,000원 / 1380 = 14.49달러)
            BigDecimal usdBudget = budget.divide(rate, 4, RoundingMode.DOWN);
            if (usdBudget.compareTo(BigDecimal.ONE) < 0) {
                throw new ServiceException(400, "예산이 너무 적습니다. " + rate.setScale(0, RoundingMode.DOWN) + "원 이상 입력하세요.");
            }
            // CheapShark 는 정수 달러만 받으므로 올림(15달러)으로 요청해 $14.01~14.49 게임이 빠지지 않게 하고,
            // 아래에서 원화 환산가가 예산을 넘는 항목($14.50~15)을 서버에서 제거한다
            upperPrice = usdBudget.setScale(0, RoundingMode.CEILING).intValue();
            params.put("upperPrice", String.valueOf(upperPrice));
        }
        if (keyword.isEmpty()) {
            params.put("onSale", "1");     // 추천 목록은 할인 중인 게임만
        } else {
            params.put("title", keyword);  // 제목 검색은 할인 여부와 관계없이
        }

        String url = AppConfig.cheapSharkBaseUrl() + "/deals?" + HttpApiUtil.query(params);
        ApiResponse res;
        JsonArray arr;
        try {
            res = HttpApiUtil.get(url);
            arr = JsonParser.parseString(res.getBody()).getAsJsonArray();
        } catch (ApiException e) {
            if (e.isTooManyRequests()) {
                throw new ServiceException(502, "가격 정보 요청이 많습니다. 잠시 후 다시 시도해 주세요.");
            }
            throw new ServiceException(502, "게임 목록을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
        } catch (JsonParseException | IllegalStateException e) {
            throw new ServiceException(502, "게임 목록 응답을 해석하지 못했습니다.");
        }

        List<GameDTO> items = new ArrayList<>();
        int removed = 0;
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            GameDTO g = fromCheapSharkDeal(el.getAsJsonObject());
            if (g == null) continue;   // 스팀 앱 ID 없는 항목은 상세로 연결할 수 없으므로 제외
            fillEstimates(g, rate);
            // 서버에서 원화 환산가를 다시 계산해 예산 초과 항목 제거
            if (budget != null && g.getEstimatedPriceKrw() != null
                    && budget.compareTo(BigDecimal.valueOf(g.getEstimatedPriceKrw())) < 0) {
                removed++;
                continue;
            }
            items.add(g);
        }

        int totalPages = 0;
        String header = res.header("X-Total-Page-Count");
        if (header != null) {
            try {
                totalPages = Integer.parseInt(header.trim());
            } catch (NumberFormatException ignore) {
                totalPages = 0;
            }
        }
        if (totalPages == 0 && !items.isEmpty()) totalPages = page + 1;
        totalPages = Math.min(totalPages, MAX_PAGES);   // 너무 많으면 앞 10페이지까지만

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("page", page);
        data.put("totalPages", totalPages);
        data.put("pageSize", PAGE_SIZE);
        data.put("sort", sortKey);
        data.put("q", keyword);
        data.put("budgetKrw", budget == null ? null : budget.intValue());
        data.put("upperPriceUsd", upperPrice);
        data.put("exchangeRate", rate.intValue());
        data.put("removedCount", removed);
        return data;
    }

    // ===================== 상세 =====================

    // 캐시 단순화: DB 에 있고 60분 이내면 DB 사용, 아니면 두 API 호출 후 DB 저장
    public Detail getDetail(long appId) throws ServiceException, SQLException {
        if (appId <= 0) throw new ServiceException(400, "잘못된 게임 번호입니다.");
        BigDecimal rate = AppConfig.exchangeRate();

        GameDTO cached = gameDAO.findByAppId(appId);
        LocalDateTime now = LocalDateTime.now();
        if (cached != null && cached.getLastSyncedAt() != null
                && cached.getLastSyncedAt().isAfter(now.minusMinutes(AppConfig.detailRefreshMinutes()))) {
            fillEstimates(cached, rate);
            return new Detail(cached, null);
        }

        GameDTO g = cached != null ? cached : new GameDTO();
        g.setSteamAppId(appId);

        // 두 API 를 동시에 요청 (순서대로 부르면 대기 시간이 두 배)
        Map<String, String> csParams = new LinkedHashMap<>();
        csParams.put("storeID", AppConfig.cheapSharkStoreId());
        csParams.put("steamAppID", String.valueOf(appId));
        Map<String, String> steamParams = new LinkedHashMap<>();
        steamParams.put("appids", String.valueOf(appId));
        steamParams.put("cc", AppConfig.steamCountry());
        steamParams.put("l", AppConfig.steamLang());
        CompletableFuture<ApiResponse> csCall =
                HttpApiUtil.getAsync(AppConfig.cheapSharkBaseUrl() + "/deals?" + HttpApiUtil.query(csParams));
        CompletableFuture<ApiResponse> steamCall =
                HttpApiUtil.getAsync(AppConfig.steamBaseUrl() + "/appdetails?" + HttpApiUtil.query(steamParams));
        // 역대 최저가는 CheapShark 게임 ID 가 필요하다. 이미 알고 있으면(DB) 같이 동시에 요청
        String knownGameId = cached == null ? null : cached.getCheapsharkGameId();
        CompletableFuture<ApiResponse> lowCall = knownGameId == null ? null : HttpApiUtil.getAsync(lowestPriceUrl(knownGameId));

        // 1) CheapShark: USD 가격, dealID, 썸네일
        boolean csOk = false;
        boolean csFound = false;
        boolean csTooMany = false;
        try {
            ApiResponse res = HttpApiUtil.await(csCall);
            JsonArray arr = JsonParser.parseString(res.getBody()).getAsJsonArray();
            csOk = true;
            GameDTO deal = null;
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    deal = fromCheapSharkDeal(el.getAsJsonObject());
                    if (deal != null && deal.getSteamAppId() == appId) break;
                    deal = null;
                }
            }
            if (deal != null) {
                csFound = true;
                g.setCheapsharkGameId(deal.getCheapsharkGameId());
                g.setDealId(deal.getDealId());
                g.setSalePriceUsd(deal.getSalePriceUsd());
                g.setNormalPriceUsd(deal.getNormalPriceUsd());
                g.setSavingsPercent(deal.getSavingsPercent());
                g.setMetacriticScore(deal.getMetacriticScore());
                g.setThumbUrl(deal.getThumbUrl());
                if (g.getTitle() == null) g.setTitle(deal.getTitle());
            } else {
                // 현재 스팀 딜이 없음 -> 구매 링크 숨김
                g.setDealId(null);
            }
        } catch (ApiException e) {
            csTooMany = e.isTooManyRequests();
        } catch (JsonParseException | IllegalStateException e) {
            // 응답 형식 오류 -> 실패로 처리
        }

        // 2) Steam Store: 원화 가격, 장르, 설명, 이미지
        boolean steamOk = false;
        boolean steamFound = false;
        try {
            ApiResponse res = HttpApiUtil.await(steamCall);
            JsonObject root = JsonParser.parseString(res.getBody()).getAsJsonObject();
            JsonObject app = root.getAsJsonObject(String.valueOf(appId));   // 최상위 키가 앱 ID 문자열
            steamOk = true;
            if (app != null && app.has("success") && app.get("success").getAsBoolean() && app.has("data")) {
                steamFound = true;
                applySteamData(g, app.getAsJsonObject("data"));
            }
        } catch (ApiException e) {
            // 실패 -> CheapShark/DB 정보만 표시
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            // 응답 형식 오류
        }

        // 3) CheapShark 역대 최저가 (실패해도 상세 표시에는 영향 없음)
        String gameId = g.getCheapsharkGameId();
        if (gameId != null && !gameId.equals(knownGameId)) {
            lowCall = HttpApiUtil.getAsync(lowestPriceUrl(gameId));   // 이번에 처음 알게 된 게임 ID
        }
        if (lowCall != null) {
            try {
                applyLowestPrice(g, JsonParser.parseString(HttpApiUtil.await(lowCall).getBody()).getAsJsonObject());
            } catch (ApiException | JsonParseException | IllegalStateException | ClassCastException e) {
                // 기존 값 유지
            }
        }

        // 둘 다 실패: DB 데이터가 있으면 그걸 표시
        if (!csOk && !steamOk) {
            if (cached != null && cached.getTitle() != null) {
                fillEstimates(cached, rate);
                return new Detail(cached, csTooMany
                        ? "가격 정보 요청이 많아 저장된 정보를 표시합니다."
                        : "외부 API에 연결할 수 없어 저장된 정보를 표시합니다.");
            }
            throw new ServiceException(502, "게임 정보를 일시적으로 불러올 수 없습니다.");
        }
        // 두 API 모두에 없는 게임은 DB 에 새로 저장하지 않는다 (아무 앱 ID 로 쓰레기 데이터가 쌓이는 것 방지)
        if (!csFound && !steamFound && cached == null) {
            throw new ServiceException(404, "게임 정보를 찾을 수 없습니다.");
        }
        if (g.getTitle() == null || g.getTitle().isBlank()) {
            throw new ServiceException(404, "게임 정보를 찾을 수 없습니다.");
        }

        // 두 API 가 모두 정상 응답했을 때만 동기화 시각 갱신
        // (한쪽이 실패하면 이전 시각을 유지해서, 다음에 열 때 다시 조회하도록 한다)
        if (csOk && steamOk) {
            g.setLastSyncedAt(now);
        }
        gameDAO.upsert(g);
        GameDTO saved = gameDAO.findByAppId(appId);   // 저장된 장르까지 다시 읽기
        if (saved == null) saved = g;
        fillEstimates(saved, rate);

        String notice = null;
        if (csTooMany) notice = "가격 비교 정보 요청이 많아 일부 정보는 저장된 값으로 표시합니다.";
        else if (!csOk) notice = "CheapShark 가격 정보를 불러오지 못해 저장된 값으로 표시합니다.";
        else if (steamOk && !steamFound) notice = "한국 스팀 상점 정보가 없어 CheapShark 정보만 표시합니다.";
        else if (!steamOk) notice = "스팀 상점 정보를 불러오지 못해 저장된 값으로 표시합니다.";
        return new Detail(saved, notice);
    }

    // 찜·리뷰 전에 게임이 DB 에 있는지 확인하고, 없으면 상세 조회로 저장 -> game_id 반환
    public long ensureGame(long appId) throws ServiceException, SQLException {
        if (appId <= 0) throw new ServiceException(400, "잘못된 게임 번호입니다.");
        Long gameId = gameDAO.findGameId(appId);
        if (gameId != null) return gameId;
        Detail d = getDetail(appId);
        if (d.game.getGameId() == null) throw new ServiceException(404, "게임 정보를 찾을 수 없습니다.");
        return d.game.getGameId();
    }

    public Long findGameId(long appId) throws SQLException {
        return gameDAO.findGameId(appId);
    }

    // ===================== 변환 도우미 =====================

    private static String lowestPriceUrl(String cheapSharkGameId) {
        return AppConfig.cheapSharkBaseUrl() + "/games?" + HttpApiUtil.query(Map.of("id", cheapSharkGameId));
    }

    // {"cheapestPriceEver": {"price": "0.99", "date": 1561485700}, ...}
    private void applyLowestPrice(GameDTO g, JsonObject root) {
        if (!root.has("cheapestPriceEver") || !root.get("cheapestPriceEver").isJsonObject()) return;
        JsonObject low = root.getAsJsonObject("cheapestPriceEver");
        BigDecimal price = toDecimal(str(low, "price"), 2);
        Long epoch = toLong(str(low, "date"));
        if (price == null) return;
        g.setCheapestPriceUsd(price);
        g.setCheapestPriceDate(epoch == null ? null
                : Instant.ofEpochSecond(epoch).atZone(ZoneId.of("Asia/Seoul")).toLocalDate().toString());
    }

    // 지금 가격 vs 역대 최저가 → "지금 사도 될까?" 판단
    //  best : 지금 가격이 역대 최저가 이하
    //  near : 역대 최저가보다 15% 이내 또는 0.5달러 이내로 비쌈
    //  wait : 그보다 비쌈 → 다음 할인을 기다려 보기
    //  비교는 같은 기준(CheapShark 달러 가격)끼리만 한다.
    //  (스팀 한국 가격은 달러 x 환율과 다르므로 원화로 바꿔 비교하면 화면의 원화 가격과 숫자가 맞지 않음)
    static void fillPriceVerdict(GameDTO g, BigDecimal rate) {
        g.setPriceVerdict(null);
        g.setPriceVerdictText(null);
        g.setCheapestPriceKrw(g.getCheapestPriceUsd() == null ? null
                : g.getCheapestPriceUsd().multiply(rate).setScale(0, RoundingMode.HALF_UP).intValue());
        BigDecimal now = g.getSalePriceUsd();
        BigDecimal low = g.getCheapestPriceUsd();
        if (g.isFree() || now == null || low == null) return;

        BigDecimal diff = now.subtract(low);
        int percent = low.signum() == 0 ? 0
                : diff.multiply(BigDecimal.valueOf(100)).divide(low, 0, RoundingMode.HALF_UP).intValue();
        if (diff.signum() <= 0) {
            g.setPriceVerdict("best");
            g.setPriceVerdictText("현재 가격이 역대 최저가입니다. 지금 구매하기 좋은 시기입니다.");
        } else if (now.compareTo(low.multiply(new BigDecimal("1.15"))) <= 0 || diff.compareTo(new BigDecimal("0.50")) <= 0) {
            g.setPriceVerdict("near");
            g.setPriceVerdictText("역대 최저가에 가까운 가격입니다. (차이 $" + diff.toPlainString() + ")");
        } else {
            g.setPriceVerdict("wait");
            g.setPriceVerdictText("역대 최저가보다 $" + diff.toPlainString() + "(" + percent + "%) 비쌉니다. 다음 할인을 기다려 보는 것도 좋습니다.");
        }
    }

    // CheapShark /deals 항목 하나 -> GameDTO (BundleService 에서도 사용)
    static GameDTO fromCheapSharkDeal(JsonObject o) {
        Long appId = toLong(str(o, "steamAppID"));
        if (appId == null || appId <= 0) return null;
        GameDTO g = new GameDTO();
        g.setSteamAppId(appId);
        g.setTitle(str(o, "title"));
        g.setCheapsharkGameId(str(o, "gameID"));
        g.setDealId(str(o, "dealID"));   // 이미 URL 인코딩된 값 그대로 사용
        g.setSalePriceUsd(toDecimal(str(o, "salePrice"), 2));
        g.setNormalPriceUsd(toDecimal(str(o, "normalPrice"), 2));
        g.setSavingsPercent(toDecimal(str(o, "savings"), 2));
        Integer meta = toInt(str(o, "metacriticScore"));
        g.setMetacriticScore(meta == null || meta == 0 ? null : meta);   // 0 = 정보 없음
        g.setThumbUrl(str(o, "thumb"));
        g.setSteamRatingText(str(o, "steamRatingText"));
        g.setSteamRatingPercent(toInt(str(o, "steamRatingPercent")));
        g.setSteamRatingCount(toInt(str(o, "steamRatingCount")));
        return g;
    }

    private void applySteamData(GameDTO g, JsonObject d) {
        String name = str(d, "name");
        if (name != null && !name.isBlank()) g.setTitle(name);
        g.setFree(d.has("is_free") && d.get("is_free").getAsBoolean());

        JsonObject price = d.has("price_overview") && d.get("price_overview").isJsonObject()
                ? d.getAsJsonObject("price_overview") : null;
        if (price != null) {
            // initial, final 은 100을 곱한 값 -> 100으로 나눠서 저장 (2150000 -> 21,500원)
            Long fin = toLong(str(price, "final"));
            Long init = toLong(str(price, "initial"));
            g.setSteamPriceKrw(fin == null ? null : (int) (fin / 100));
            g.setSteamNormalPriceKrw(init == null ? null : (int) (init / 100));
            g.setSteamDiscountPercent(toInt(str(price, "discount_percent")));
        } else {
            // 무료 게임 또는 한국 가격 없음
            g.setSteamPriceKrw(null);
            g.setSteamNormalPriceKrw(null);
            g.setSteamDiscountPercent(null);
        }

        g.setShortDescription(cleanText(str(d, "short_description")));
        String header = str(d, "header_image");
        if (header != null) g.setHeaderImageUrl(header);

        List<String> genres = new ArrayList<>();
        if (d.has("genres") && d.get("genres").isJsonArray()) {
            for (JsonElement el : d.getAsJsonArray("genres")) {
                if (!el.isJsonObject()) continue;
                String desc = str(el.getAsJsonObject(), "description");
                if (desc != null && !desc.isBlank() && desc.length() <= 50 && !genres.contains(desc)) genres.add(desc.trim());
            }
        }
        g.setGenres(genres);

        List<String> shots = new ArrayList<>();
        if (d.has("screenshots") && d.get("screenshots").isJsonArray()) {
            for (JsonElement el : d.getAsJsonArray("screenshots")) {
                if (shots.size() >= MAX_SCREENSHOTS) break;
                if (!el.isJsonObject()) continue;
                String path = str(el.getAsJsonObject(), "path_full");
                if (path != null && path.startsWith("https://")) shots.add(path);
            }
        }
        g.setScreenshots(shots);
    }

    // 달러 가격 x 환율 = 원화 환산가 (반올림)
    public static void fillEstimates(GameDTO g, BigDecimal rate) {
        if (g.getSalePriceUsd() != null) {
            g.setEstimatedPriceKrw(g.getSalePriceUsd().multiply(rate).setScale(0, RoundingMode.HALF_UP).intValue());
        }
        if (g.getNormalPriceUsd() != null) {
            g.setEstimatedNormalPriceKrw(g.getNormalPriceUsd().multiply(rate).setScale(0, RoundingMode.HALF_UP).intValue());
        }
        fillPriceVerdict(g, rate);
    }

    // 예산 검증 (메인·찜 목록 공통): 빈 값이면 null(제한 없음), 1원 ~ 10,000,000원
    public static Integer parseBudget(String s) throws ServiceException {
        if (s == null || s.isBlank()) return null;
        String digits = s.replace(",", "").trim();
        if (!digits.matches("\\d{1,9}")) throw new ServiceException(400, "예산은 0보다 큰 숫자(원)로 입력하세요.");
        int b = Integer.parseInt(digits);
        if (b <= 0) throw new ServiceException(400, "예산은 0보다 커야 합니다.");
        if (b > MAX_BUDGET) throw new ServiceException(400, "예산은 10,000,000원 이하로 입력하세요.");
        return b;
    }

    private int parsePage(String s) throws ServiceException {
        if (s == null || s.isBlank()) return 0;
        int p;
        try {
            p = Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(400, "페이지 번호가 올바르지 않습니다.");
        }
        if (p < 0) throw new ServiceException(400, "페이지 번호가 올바르지 않습니다.");
        if (p >= MAX_PAGES) throw new ServiceException(400, "목록은 " + MAX_PAGES + "페이지까지 볼 수 있습니다.");
        return p;
    }

    // 스팀 설명에 섞인 HTML 태그 제거 + 엔티티 복원 (화면에는 textContent 로 출력)
    //  &lt;b&gt; 처럼 인코딩된 태그도 지워지도록 < > 를 먼저 복원한 뒤 태그를 제거한다
    static String cleanText(String s) {
        if (s == null) return null;
        String t = s.replace("&lt;", "<").replace("&gt;", ">")
                .replaceAll("<[^>]*>", " ")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replaceAll("\\s+", " ").trim();
        if (t.length() > 2000) t = t.substring(0, 2000);
        return t.isEmpty() ? null : t;
    }

    private static String str(JsonObject o, String key) {
        JsonElement el = o.get(key);
        if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) return null;
        return el.getAsString();
    }

    private static Long toLong(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer toInt(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal toDecimal(String s, int scale) {
        if (s == null || s.isBlank()) return null;
        try {
            return new BigDecimal(s.trim()).setScale(scale, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
