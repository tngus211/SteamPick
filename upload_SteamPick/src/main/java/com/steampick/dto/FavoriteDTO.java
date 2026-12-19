package com.steampick.dto;

// 찜 목록 항목 (화면/JSON 응답용)
public class FavoriteDTO {
    private long gameId;
    private long appId;
    private String title;
    private String imageUrl;
    private Integer priceKrw;            // 총액 계산에 쓰는 원화 가격 (모르면 null)
    private Integer normalPriceKrw;      // 할인 전 정가 (취소선 표시용)
    private String priceSource;          // steam: 스팀 원화가, estimate: 달러 환산가, free: 무료, null: 정보 없음
    private Integer discountPercent;

    public long getGameId() { return gameId; }
    public void setGameId(long gameId) { this.gameId = gameId; }
    public long getAppId() { return appId; }
    public void setAppId(long appId) { this.appId = appId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Integer getPriceKrw() { return priceKrw; }
    public void setPriceKrw(Integer priceKrw) { this.priceKrw = priceKrw; }
    public Integer getNormalPriceKrw() { return normalPriceKrw; }
    public void setNormalPriceKrw(Integer normalPriceKrw) { this.normalPriceKrw = normalPriceKrw; }
    public String getPriceSource() { return priceSource; }
    public void setPriceSource(String priceSource) { this.priceSource = priceSource; }
    public Integer getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(Integer discountPercent) { this.discountPercent = discountPercent; }
}
