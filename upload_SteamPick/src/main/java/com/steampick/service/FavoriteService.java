package com.steampick.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.steampick.dao.FavoriteDAO;
import com.steampick.dto.FavoriteDTO;
import com.steampick.dto.GameDTO;
import com.steampick.util.AppConfig;

// 찜 추가·해제·목록 + 찜한 게임 총액 vs 예산 비교
public class FavoriteService {
    // 찜 목록을 열 때 아직 외부 API 로 가격을 받아 오지 못한 게임은 최대 이 개수만큼 동시에 조회한다
    private static final int MAX_SYNC_ON_LIST = 3;

    private final FavoriteDAO favoriteDAO = new FavoriteDAO();
    private final GameService gameService = new GameService();

    public void add(int memberNo, long appId) throws ServiceException, SQLException {
        long gameId = gameService.ensureGame(appId);
        if (favoriteDAO.exists(memberNo, gameId)) throw new ServiceException(409, "이미 찜한 게임입니다.");
        try {
            favoriteDAO.insert(memberNo, gameId);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ServiceException(409, "이미 찜한 게임입니다.");
        }
    }

    public void remove(int memberNo, long appId) throws ServiceException, SQLException {
        Long gameId = gameService.findGameId(appId);
        if (gameId == null || !favoriteDAO.delete(memberNo, gameId)) {
            throw new ServiceException(404, "찜 목록에 없는 게임입니다.");
        }
    }

    public boolean isFavorited(int memberNo, Long gameId) throws SQLException {
        return gameId != null && favoriteDAO.exists(memberNo, gameId);
    }

    public Map<String, Object> list(int memberNo, String budgetStr) throws ServiceException, SQLException {
        Integer budget = GameService.parseBudget(budgetStr);   // 메인과 같은 규칙 (1원 ~ 1천만 원)
        BigDecimal rate = AppConfig.exchangeRate();

        List<GameDTO> games = favoriteDAO.listGames(memberNo);
        syncMissing(games);

        List<FavoriteDTO> items = new ArrayList<>();
        long total = 0;
        int unknown = 0;
        for (GameDTO g : games) {
            FavoriteDTO f = new FavoriteDTO();
            f.setGameId(g.getGameId());
            f.setAppId(g.getSteamAppId());
            f.setTitle(g.getTitle());
            f.setImageUrl(g.getHeaderImageUrl() != null ? g.getHeaderImageUrl() : g.getThumbUrl());

            // 스팀 원화 가격 우선, 없으면 달러 x 환율
            if (g.getSteamPriceKrw() != null) {
                f.setPriceKrw(g.getSteamPriceKrw());
                f.setNormalPriceKrw(g.getSteamNormalPriceKrw());
                f.setPriceSource("steam");
                f.setDiscountPercent(g.getSteamDiscountPercent());
            } else if (g.isFree()) {
                f.setPriceKrw(0);
                f.setPriceSource("free");
            } else if (g.getSalePriceUsd() != null) {
                f.setPriceKrw(toKrw(g.getSalePriceUsd(), rate));
                f.setNormalPriceKrw(g.getNormalPriceUsd() == null ? null : toKrw(g.getNormalPriceUsd(), rate));
                f.setPriceSource("estimate");
                if (g.getSavingsPercent() != null) f.setDiscountPercent(g.getSavingsPercent().setScale(0, RoundingMode.HALF_UP).intValue());
            }

            if (f.getPriceKrw() != null) total += f.getPriceKrw();
            else unknown++;
            items.add(f);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("totalKrw", total);
        data.put("budgetKrw", budget);
        data.put("overBudgetKrw", budget == null ? null : total - budget);   // 양수: 초과, 0 이하: 예산 안
        data.put("unknownCount", unknown);
        data.put("exchangeRate", rate.intValue());
        return data;
    }

    // 한 번도 동기화되지 않은 게임(last_synced_at = NULL)은 상세 조회로 가격을 채운다
    //  - 순서대로 부르면 외부 API 가 느릴 때 게임 수만큼 기다리게 되므로 동시에 조회한다
    //  - 외부 API 실패 시 그 게임은 "가격 정보 없음"으로 표시
    private void syncMissing(List<GameDTO> games) {
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < games.size() && targets.size() < MAX_SYNC_ON_LIST; i++) {
            if (games.get(i).getLastSyncedAt() == null) targets.add(i);
        }
        if (targets.isEmpty()) return;

        List<CompletableFuture<GameDTO>> calls = new ArrayList<>();
        for (int i : targets) {
            long appId = games.get(i).getSteamAppId();
            calls.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return gameService.getDetail(appId).game;
                } catch (ServiceException | SQLException e) {
                    return null;
                }
            }));
        }
        for (int k = 0; k < targets.size(); k++) {
            GameDTO synced = calls.get(k).join();
            if (synced != null) games.set(targets.get(k), synced);
        }
    }

    private static int toKrw(BigDecimal usd, BigDecimal rate) {
        return usd.multiply(rate).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
