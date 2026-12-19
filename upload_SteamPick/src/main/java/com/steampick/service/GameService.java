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
import java.util.concurrent.ConcurrentHashMap;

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

    // 화면에서 고를 수 있는 스팀 공식 장르 (Steam 한국어 장르 이름과 같아야 함)
    public static final List<String> GENRES = List.of("액션", "어드벤처", "RPG", "전략", "시뮬레이션", "인디", "캐주얼", "레이싱", "스포츠");
    private static final int GENRE_PAGE_SIZE = 60;      // 장르로 거르려고 CheapShark 에서 한 번에 훑는 개수
    private static final int MAX_SCANS_PER_REQUEST = 4; // 한 번 요청에서 CheapShark 를 훑는 최대 횟수 (응답 지연·호출 제한 방지)
    private static final int GENRE_SCAN_MAX_PAGES = 10; // 장르 검색이 훑는 CheapShark 최대 페이지 수 (60개 x 10)
    private static final long GENRE_SCAN_TTL_MS = 10 * 60 * 1000L;
    private static final Map<String, GenreScan> GENRE_SCANS = new ConcurrentHashMap<>();
    private static final int MAX_GENRE_LOOKUPS = 60;    // 한 번 요청에서 Steam 에 새로 물어볼 최대 게임 수 (호출 제한 방지)
    // 한 번 알아낸 장르는 서버가 켜져 있는 동안 기억 (다음 검색부터 Steam 호출 없이 바로 거름)
    private static final Map<Long, List<String>> GENRE_CACHE = new ConcurrentHashMap<>();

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
        return listDeals(budgetStr, sort, pageStr, q, null);
    }

    public Map<String, Object> listDeals(String budgetStr, String sort, String pageStr, String q, String genreStr) throws ServiceException {
        String genre = genreStr == null ? "" : genreStr.trim();
        if (!genre.isEmpty() && !GENRES.contains(genre)) {
            throw new ServiceException(400, "지원하지 않는 장르입니다.");
        }
        boolean byGenre = !genre.isEmpty();
        BigDecimal rate = AppConfig.exchangeRate();
        Integer budgetKrw = parseBudget(budgetStr);   // null 이면 예산 제한 없음
        BigDecimal budget = budgetKrw == null ? null : BigDecimal.valueOf(budgetKrw);
        int page = parsePage(pageStr);
        String sortKey = SORTS.containsKey(sort) ? sort : "savings";
        String keyword = q == null ? "" : q.trim();
        if (keyword.length() > 100) keyword = keyword.substring(0, 100);

        Integer upperPrice = null;
        if (budget != null) {
            // 원화 -> 달러 환산 (예: 20,000원 / 1380 = 14.49달러)
            BigDecimal usdBudget = budget.divide(rate, 4, RoundingMode.DOWN);
            if (usdBudget.compareTo(BigDecimal.ONE) < 0) {
                throw new ServiceException(400, "예산이 너무 적습니다. " + rate.setScale(0, RoundingMode.DOWN) + "원 이상 입력하세요.");
            }
            // CheapShark 는 정수 달러만 받으므로 올림(15달러)으로 요청해 $14.01~14.49 게임이 빠지지 않게 하고,
            // fetchDeals 에서 원화 환산가가 예산을 넘는 항목($14.50~15)을 서버에서 제거한다
            upperPrice = usdBudget.setScale(0, RoundingMode.CEILING).intValue();
        }

        List<GameDTO> items;
        int totalPages;
        int removed;
        if (!byGenre) {
            Fetched f = fetchDeals(page, PAGE_SIZE, sortKey, upperPrice, budget, keyword, rate);
            items = f.items;
            removed = f.removed;
            totalPages = f.totalPages;
            if (totalPages == 0 && !items.isEmpty()) totalPages = page + 1;
            totalPages = Math.min(totalPages, MAX_PAGES);   // 너무 많으면 앞 10페이지까지만
        } else {
            // 장르 모드: CheapShark 를 여러 장 훑어서 해당 장르 게임을 모은 뒤, 페이지를 만든다
            String key = genre + "|" + sortKey + "|" + (budget == null ? "" : budget.toPlainString()) + "|" + keyword;
            GenreScan scan = genreScanFor(key);
            synchronized (scan) {
                // 페이지마다 "몇 번째 게임부터 보여 주는지"를 기억한다.
                // 예) 1페이지가 21개로 끝났으면 2페이지는 22번째 게임부터 시작 → 중간 게임이 건너뛰어지지 않음
                while (scan.pageStarts.size() <= page) {
                    // 앞 페이지를 거치지 않고 바로 들어온 경우: 앞 페이지는 24개씩이라고 보고 시작 위치를 정한다
                    scan.pageStarts.add(scan.pageStarts.get(scan.pageStarts.size() - 1) + PAGE_SIZE);
                }
                int start = scan.pageStarts.get(page);
                // 이 페이지의 끝: 다음 페이지 시작이 이미 정해져 있으면 거기까지, 아니면 24개
                int end = scan.pageStarts.size() > page + 1 ? scan.pageStarts.get(page + 1) : start + PAGE_SIZE;
                int scans = 0;
                int lookupsLeft = MAX_GENRE_LOOKUPS;   // 이번 요청에서 Steam 에 새로 물어볼 수 있는 남은 게임 수
                while (scan.matched.size() < end && !scan.exhausted && scans < MAX_SCANS_PER_REQUEST) {
                    Fetched f = fetchDeals(scan.nextPage, GENRE_PAGE_SIZE, sortKey, upperPrice, budget, keyword, rate);
                    // 남은 횟수로 이 묶음의 장르를 다 확인할 수 없으면 여기서 멈추고 다음 요청에서 이어서 확인한다
                    // (장르를 모르는 채로 넘어가면 그 게임이 결과에서 빠지므로)
                    if (scans > 0 && countUnknownGenres(f.items) > lookupsLeft) break;
                    lookupsLeft -= attachGenres(f.items, lookupsLeft);
                    for (GameDTO g : f.items) {
                        if (g.getGenres().contains(genre) && scan.seen.add(g.getSteamAppId())) scan.matched.add(g);
                    }
                    scan.removed += f.removed;
                    scan.nextPage++;
                    scans++;
                    if (f.rawCount < GENRE_PAGE_SIZE || (f.totalPages > 0 && scan.nextPage >= f.totalPages)
                            || scan.nextPage >= GENRE_SCAN_MAX_PAGES) {
                        scan.exhausted = true;
                    }
                }
                int size = scan.matched.size();
                int from = Math.min(start, size);
                int to = Math.min(end, size);
                items = new ArrayList<>(scan.matched.subList(from, to));
                // 이번 페이지가 끝난 위치를 다음 페이지의 시작으로 기억
                if (scan.pageStarts.size() == page + 1 && (to > from || !scan.exhausted)) scan.pageStarts.add(to);
                removed = scan.removed;

                // 총 페이지 수: 시작 위치가 정해진 페이지 + 남은 게임을 24개씩 나눈 페이지
                int last = scan.pageStarts.size() - 1;
                int remaining = size - scan.pageStarts.get(last);
                int counted = last + (remaining > 0 ? (remaining + PAGE_SIZE - 1) / PAGE_SIZE : 0);
                totalPages = scan.exhausted ? counted : Math.max(counted + 1, page + 2);   // 아직 더 훑을 수 있으면 다음 페이지 버튼을 남긴다
                totalPages = Math.min(totalPages, MAX_PAGES);   // 서버는 10페이지까지만 받으므로 버튼도 10페이지까지
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("page", page);
        data.put("totalPages", totalPages);
        data.put("pageSize", PAGE_SIZE);
        data.put("sort", sortKey);
        data.put("q", keyword);
        data.put("genre", genre);
        data.put("budgetKrw", budget == null ? null : budget.intValue());
        data.put("upperPriceUsd", upperPrice);
        data.put("exchangeRate", rate.intValue());
        data.put("removedCount", removed);
        return data;
    }

    // CheapShark /deals 한 페이지 조회 결과
    private static class Fetched {
        List<GameDTO> items = new ArrayList<>();
        int removed;
        int rawCount;      // 필터링 전 응답 개수
        int totalPages;    // X-Total-Page-Count (없으면 0)
    }

    // 장르 검색 한 번의 진행 상태 (같은 조건으로 페이지를 넘길 때 재사용)
    private static class GenreScan {
        final long created = System.currentTimeMillis();
        final List<GameDTO> matched = new ArrayList<>();
        final java.util.Set<Long> seen = new java.util.HashSet<>();
        final List<Integer> pageStarts = new ArrayList<>(List.of(0));   // 페이지별 시작 위치 (1페이지는 0번째부터)
        int nextPage = 0;
        int removed = 0;
        boolean exhausted = false;
    }

    private static GenreScan genreScanFor(String key) {
        long now = System.currentTimeMillis();
        if (GENRE_SCANS.size() > 100) GENRE_SCANS.clear();
        GenreScan scan = GENRE_SCANS.get(key);
        if (scan == null || now - scan.created > GENRE_SCAN_TTL_MS) {
            scan = new GenreScan();
            GENRE_SCANS.put(key, scan);
        }
        return scan;
    }

    private Fetched fetchDeals(int page, int pageSize, String sortKey, Integer upperPrice, BigDecimal budget,
                               String keyword, BigDecimal rate) throws ServiceException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("storeID", AppConfig.cheapSharkStoreId());
        params.put("pageNumber", String.valueOf(page));
        params.put("pageSize", String.valueOf(pageSize));
        params.put("sortBy", SORTS.get(sortKey));
        if (upperPrice != null) params.put("upperPrice", String.valueOf(upperPrice));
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

        Fetched f = new Fetched();
        f.rawCount = arr.size();
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            GameDTO g = fromCheapSharkDeal(el.getAsJsonObject());
            if (g == null) continue;   // 스팀 앱 ID 없는 항목은 상세로 연결할 수 없으므로 제외
            fillEstimates(g, rate);
            // 서버에서 원화 환산가를 다시 계산해 예산 초과 항목 제거
            if (budget != null && g.getEstimatedPriceKrw() != null
                    && budget.compareTo(BigDecimal.valueOf(g.getEstimatedPriceKrw())) < 0) {
                f.removed++;
                continue;
            }
            f.items.add(g);
        }
        String header = res.header("X-Total-Page-Count");
        if (header != null) {
            try {
                f.totalPages = Integer.parseInt(header.trim());
            } catch (NumberFormatException ignore) {
                f.totalPages = 0;
            }
        }
        return f;
    }

    // ===================== 장르 =====================

    // 서버 메모리에 장르가 없는 게임 수 (Steam 에 물어봐야 할 수도 있는 최대 개수)
    private static int countUnknownGenres(List<GameDTO> items) {
        int n = 0;
        for (GameDTO g : items) {
            if (!GENRE_CACHE.containsKey(g.getSteamAppId())) n++;
        }
        return n;
    }

    // 목록의 각 게임에 장르 채우기: 서버 메모리 -> DB -> Steam appdetails(없는 것만, 동시 요청) 순서
    // maxLookups: Steam 에 새로 물어볼 수 있는 최대 게임 수 / 반환값: 실제로 Steam 에 요청한 수
    private int attachGenres(List<GameDTO> items, int maxLookups) {
        List<Long> missing = new ArrayList<>();
        for (GameDTO g : items) {
            List<String> known = GENRE_CACHE.get(g.getSteamAppId());
            if (known != null) g.setGenres(known);
            else missing.add(g.getSteamAppId());
        }
        if (missing.isEmpty()) return 0;

        try {
            Map<Long, List<String>> fromDb = gameDAO.findGenresByAppIds(missing);
            for (GameDTO g : items) {
                List<String> list = fromDb.get(g.getSteamAppId());
                if (list != null && !list.isEmpty()) {
                    GENRE_CACHE.put(g.getSteamAppId(), list);
                    g.setGenres(list);
                }
            }
        } catch (SQLException e) {
            // DB 조회 실패 시 Steam 에서 직접 가져온다
        }

        Map<GameDTO, CompletableFuture<ApiResponse>> calls = new LinkedHashMap<>();
        for (GameDTO g : items) {
            if (calls.size() >= maxLookups) break;
            if (GENRE_CACHE.containsKey(g.getSteamAppId())) continue;
            Map<String, String> p = new LinkedHashMap<>();
            p.put("appids", String.valueOf(g.getSteamAppId()));
            p.put("filters", "genres");
            p.put("cc", AppConfig.steamCountry());
            p.put("l", AppConfig.steamLang());
            calls.put(g, HttpApiUtil.getAsync(AppConfig.steamBaseUrl() + "/appdetails?" + HttpApiUtil.query(p)));
        }
        for (Map.Entry<GameDTO, CompletableFuture<ApiResponse>> e : calls.entrySet()) {
            GameDTO g = e.getKey();
            try {
                ApiResponse res = HttpApiUtil.await(e.getValue());
                JsonObject root = JsonParser.parseString(res.getBody()).getAsJsonObject();
                JsonObject app = root.getAsJsonObject(String.valueOf(g.getSteamAppId()));
                List<String> genres = new ArrayList<>();
                if (app != null && app.has("success") && app.get("success").getAsBoolean()
                        && app.has("data") && app.get("data").isJsonObject()) {
                    JsonObject data = app.getAsJsonObject("data");
                    if (data.has("genres") && data.get("genres").isJsonArray()) {
                        for (JsonElement el : data.getAsJsonArray("genres")) {
                            if (!el.isJsonObject()) continue;
                            String desc = str(el.getAsJsonObject(), "description");
                            if (desc != null && !desc.isBlank() && !genres.contains(desc.trim())) genres.add(desc.trim());
                        }
                    }
                }
                GENRE_CACHE.put(g.getSteamAppId(), genres);   // 장르 없는 게임도 기억해서 다시 묻지 않음
                g.setGenres(genres);
            } catch (ApiException | JsonParseException | IllegalStateException | ClassCastException ex) {
                // 이번에는 장르를 못 알아냄 -> 결과에서 빠지고 다음 검색 때 다시 시도
            }
        }
        return calls.size();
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