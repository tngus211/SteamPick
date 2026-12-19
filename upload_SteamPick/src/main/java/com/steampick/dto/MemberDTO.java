package com.steampick.dto;

import java.io.Serializable;

// 회원 (세션에 저장할 때는 비밀번호 해시/솔트를 지운 사본을 저장)
public class MemberDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int memberNo;
    private String userId;
    private transient String passwordHash;
    private transient String passwordSalt;
    private String name;
    private String email;
    private String createdAt;

    // 세션 저장용: 비밀번호 정보 없는 사본
    public MemberDTO forSession() {
        MemberDTO m = new MemberDTO();
        m.memberNo = memberNo;
        m.userId = userId;
        m.name = name;
        m.email = email;
        m.createdAt = createdAt;
        return m;
    }

    public int getMemberNo() { return memberNo; }
    public void setMemberNo(int memberNo) { this.memberNo = memberNo; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getPasswordSalt() { return passwordSalt; }
    public void setPasswordSalt(String passwordSalt) { this.passwordSalt = passwordSalt; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
