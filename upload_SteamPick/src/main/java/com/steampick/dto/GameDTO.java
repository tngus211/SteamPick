package com.steampick.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 게임 정보 (games 테이블 + 화면 표시용 계산 값)
//  - CheapShark 목록 항목도 이 클래스로 담는다 (DB 저장 X)
public class GameDTO {
    private Long gameId;
    private long steamAppId;
    private String cheapsharkGameId;
    private String dealId;
    private String title;

    // CheapShark (USD)
    private BigDecimal salePriceUsd;
    private BigDecimal normalPriceUsd;
    private BigDecimal savingsPercent;
    private Integer metacriticScore;
    private String thumbUrl;
    private String steamRatingText;      // 목록 전용 (DB 저장 X)
    private Integer steamRatingPercent;  // 스팀 긍정 평가 비율 (DB 저장 X)
    private Integer steamRatingCount;    // 스팀 평가 수 (DB 저장 X)

    // 역대 최저가 (CheapShark 집계, 전체 스토어 기준)
    private BigDecimal cheapestPriceUsd;
    private String cheapestPriceDate;    // yyyy-MM-dd
    private Integer cheapestPriceKrw;    // 환산가 (화면 표시용)
    private String priceVerdict;         // best: 역대 최저가 / near: 최저가 근처 / wait: 기다려 보기 / null: 판단 불가
    private String priceVerdictText;

    // 묶음 추천용 품질 점수 (메타크리틱, 없으면 스팀 긍정 비율)
    private Integer qualityScore;

    // Steam Store (KRW)
    private Integer steamPriceKrw;
    private Integer steamNormalPriceKrw;
    private Integer steamDiscountPercent;
    private boolean free;
    private String shortDescription;
    private String headerImageUrl;
    private List<String> screenshots = new ArrayList<>();
    private List<String> genres = new ArrayList<>();

    // 환율로 계산한 원화 환산가 (화면 표시용)
    private Integer estimatedPriceKrw;
    private Integer estimatedNormalPriceKrw;

    // Gson 이 LocalDateTime 을 직렬화하지 못하므로 transient 로 제외
    private transient LocalDateTime lastSyncedAt;

    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }
    public long getSteamAppId() { return steamAppId; }
    public void setSteamAppId(long steamAppId) { this.steamAppId = steamAppId; }
    public String getCheapsharkGameId() { return cheapsharkGameId; }
    public void setCheapsharkGameId(String cheapsharkGameId) { this.cheapsharkGameId = cheapsharkGameId; }
    public String getDealId() { return dealId; }
    public void setDealId(String dealId) { this.dealId = dealId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public BigDecimal getSalePriceUsd() { return salePriceUsd; }
    public void setSalePriceUsd(BigDecimal salePriceUsd) { this.salePriceUsd = salePriceUsd; }
    public BigDecimal getNormalPriceUsd() { return normalPriceUsd; }
    public void setNormalPriceUsd(BigDecimal normalPriceUsd) { this.normalPriceUsd = normalPriceUsd; }
    public BigDecimal getSavingsPercent() { return savingsPercent; }
    public void setSavingsPercent(BigDecimal savingsPercent) { this.savingsPercent = savingsPercent; }
    public Integer getMetacriticScore() { return metacriticScore; }
    public void setMetacriticScore(Integer metacriticScore) { this.metacriticScore = metacriticScore; }
    public String getThumbUrl() { return thumbUrl; }
    public void setThumbUrl(String thumbUrl) { this.thumbUrl = thumbUrl; }
    public String getSteamRatingText() { return steamRatingText; }
    public void setSteamRatingText(String steamRatingText) { this.steamRatingText = steamRatingText; }
    public Integer getSteamRatingPercent() { return steamRatingPercent; }
    public void setSteamRatingPercent(Integer steamRatingPercent) { this.steamRatingPercent = steamRatingPercent; }
    public Integer getSteamRatingCount() { return steamRatingCount; }
    public void setSteamRatingCount(Integer steamRatingCount) { this.steamRatingCount = steamRatingCount; }
    public BigDecimal getCheapestPriceUsd() { return cheapestPriceUsd; }
    public void setCheapestPriceUsd(BigDecimal cheapestPriceUsd) { this.cheapestPriceUsd = cheapestPriceUsd; }
    public String getCheapestPriceDate() { return cheapestPriceDate; }
    public void setCheapestPriceDate(String cheapestPriceDate) { this.cheapestPriceDate = cheapestPriceDate; }
    public Integer getCheapestPriceKrw() { return cheapestPriceKrw; }
    public void setCheapestPriceKrw(Integer cheapestPriceKrw) { this.cheapestPriceKrw = cheapestPriceKrw; }
    public String getPriceVerdict() { return priceVerdict; }
    public void setPriceVerdict(String priceVerdict) { this.priceVerdict = priceVerdict; }
    public String getPriceVerdictText() { return priceVerdictText; }
    public void setPriceVerdictText(String priceVerdictText) { this.priceVerdictText = priceVerdictText; }
    public Integer getQualityScore() { return qualityScore; }
    public void setQualityScore(Integer qualityScore) { this.qualityScore = qualityScore; }
    public Integer getSteamPriceKrw() { return steamPriceKrw; }
    public void setSteamPriceKrw(Integer steamPriceKrw) { this.steamPriceKrw = steamPriceKrw; }
    public Integer getSteamNormalPriceKrw() { return steamNormalPriceKrw; }
    public void setSteamNormalPriceKrw(Integer steamNormalPriceKrw) { this.steamNormalPriceKrw = steamNormalPriceKrw; }
    public Integer getSteamDiscountPercent() { return steamDiscountPercent; }
    public void setSteamDiscountPercent(Integer steamDiscountPercent) { this.steamDiscountPercent = steamDiscountPercent; }
    public boolean isFree() { return free; }
    public void setFree(boolean free) { this.free = free; }
    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }
    public String getHeaderImageUrl() { return headerImageUrl; }
    public void setHeaderImageUrl(String headerImageUrl) { this.headerImageUrl = headerImageUrl; }
    public List<String> getScreenshots() { return screenshots; }
    public void setScreenshots(List<String> screenshots) { this.screenshots = screenshots == null ? new ArrayList<>() : screenshots; }
    public List<String> getGenres() { return genres; }
    public void setGenres(List<String> genres) { this.genres = genres == null ? new ArrayList<>() : genres; }
    public Integer getEstimatedPriceKrw() { return estimatedPriceKrw; }
    public void setEstimatedPriceKrw(Integer estimatedPriceKrw) { this.estimatedPriceKrw = estimatedPriceKrw; }
    public Integer getEstimatedNormalPriceKrw() { return estimatedNormalPriceKrw; }
    public void setEstimatedNormalPriceKrw(Integer estimatedNormalPriceKrw) { this.estimatedNormalPriceKrw = estimatedNormalPriceKrw; }
    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
}
