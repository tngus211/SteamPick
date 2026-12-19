package com.steampick.dto;

// 리뷰 (작성자 아이디·이름, 게임 제목은 JOIN 으로 채움)
public class ReviewDTO {
    private int reviewId;
    private long gameId;
    private long steamAppId;
    private String gameTitle;
    private transient int memberNo;      // 응답 JSON 에는 회원번호를 내보내지 않음
    private String writerId;
    private String writerName;
    private int rating;
    private String content;
    private String createdAt;
    private String updatedAt;
    private boolean edited;              // 수정된 적 있는지
    private boolean mine;                // 로그인한 회원 본인의 리뷰인지

    public int getReviewId() { return reviewId; }
    public void setReviewId(int reviewId) { this.reviewId = reviewId; }
    public long getGameId() { return gameId; }
    public void setGameId(long gameId) { this.gameId = gameId; }
    public long getSteamAppId() { return steamAppId; }
    public void setSteamAppId(long steamAppId) { this.steamAppId = steamAppId; }
    public String getGameTitle() { return gameTitle; }
    public void setGameTitle(String gameTitle) { this.gameTitle = gameTitle; }
    public int getMemberNo() { return memberNo; }
    public void setMemberNo(int memberNo) { this.memberNo = memberNo; }
    public String getWriterId() { return writerId; }
    public void setWriterId(String writerId) { this.writerId = writerId; }
    public String getWriterName() { return writerName; }
    public void setWriterName(String writerName) { this.writerName = writerName; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public boolean isEdited() { return edited; }
    public void setEdited(boolean edited) { this.edited = edited; }
    public boolean isMine() { return mine; }
    public void setMine(boolean mine) { this.mine = mine; }
}
