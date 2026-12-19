package com.steampick.service;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;

import com.steampick.dao.MemberDAO;
import com.steampick.dto.MemberDTO;
import com.steampick.util.PasswordUtil;

// 회원가입 / 로그인 / 탈퇴 (서버 측 입력 검증 포함)
//  - 아이디는 영문 대소문자를 구분하지 않는다: 가입·로그인 모두 소문자로 바꿔서 저장·조회 (Test1 = test1)
//  - 비밀번호는 4~64자
public class MemberService {
    public static final int PASSWORD_MIN = 4;
    public static final int PASSWORD_MAX = 64;
    private static final String ID_RULE = "[a-z0-9_]{4,20}";
    private static final String EMAIL_RULE = "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}";

    // 로그인 결과: 성공이면 member, 실패면 error (NOT_MEMBER: 가입되지 않은 아이디 / WRONG_PASSWORD: 비밀번호 틀림)
    public enum LoginError { NOT_MEMBER, WRONG_PASSWORD }

    public record LoginResult(MemberDTO member, LoginError error) {
        public boolean ok() {
            return member != null;
        }
    }

    private final MemberDAO memberDAO = new MemberDAO();

    // 아이디 정규화 (앞뒤 공백 제거 + 소문자)
    public static String normalizeId(String userId) {
        return userId == null ? null : userId.trim().toLowerCase(Locale.ROOT);
    }

    // 가입 성공 시 null, 실패 시 사용자에게 보여줄 오류 문구
    public String signup(String userId, String password, String password2, String name, String email) throws SQLException {
        userId = normalizeId(userId);
        if (userId == null || !userId.matches(ID_RULE)) return "아이디는 4~20자의 영문, 숫자, 밑줄(_)만 사용할 수 있습니다.";
        if (password == null || password.length() < PASSWORD_MIN) return "비밀번호는 " + PASSWORD_MIN + "자 이상 입력해 주세요.";
        if (password.length() > PASSWORD_MAX) return "비밀번호는 " + PASSWORD_MAX + "자 이하로 입력해 주세요.";
        if (!password.equals(password2)) return "비밀번호가 일치하지 않습니다.";
        if (name == null || name.isBlank()) return "이름을 입력해 주세요.";
        if (name.length() > 50) return "이름은 50자 이하로 입력해 주세요.";
        if (email == null || email.length() > 100 || !email.matches(EMAIL_RULE)) return "올바른 이메일 주소를 입력해 주세요.";
        if (memberDAO.existsUserId(userId)) return "이미 사용 중인 아이디입니다.";
        if (memberDAO.existsEmail(email)) return "이미 가입된 이메일입니다.";

        MemberDTO m = new MemberDTO();
        m.setUserId(userId);
        m.setName(name.trim());
        m.setEmail(email);
        String salt = PasswordUtil.newSalt();
        m.setPasswordSalt(salt);
        m.setPasswordHash(PasswordUtil.hash(password, salt));
        try {
            memberDAO.insert(m);
        } catch (SQLIntegrityConstraintViolationException e) {
            return "이미 사용 중인 아이디 또는 이메일입니다.";   // 동시에 가입한 경우
        }
        return null;
    }

    // 로그인: 성공 시 세션용 회원 정보, 실패 시 이유 (가입 안 된 아이디인지 / 비밀번호가 틀렸는지)
    public LoginResult login(String userId, String password) throws SQLException {
        userId = normalizeId(userId);
        if (userId == null || userId.isEmpty()) return new LoginResult(null, LoginError.NOT_MEMBER);
        MemberDTO m = memberDAO.findByUserId(userId);
        if (m == null) return new LoginResult(null, LoginError.NOT_MEMBER);
        if (password == null || password.isEmpty()
                || !PasswordUtil.verify(password, m.getPasswordSalt(), m.getPasswordHash())) {
            return new LoginResult(null, LoginError.WRONG_PASSWORD);
        }
        return new LoginResult(m.forSession(), null);
    }

    // 비밀번호 재확인 후 탈퇴 (성공 true)
    public boolean withdraw(int memberNo, String password) throws SQLException {
        MemberDTO m = memberDAO.findByNo(memberNo);
        if (m == null || password == null || password.isEmpty()) return false;
        if (!PasswordUtil.verify(password, m.getPasswordSalt(), m.getPasswordHash())) return false;
        return memberDAO.delete(memberNo);
    }
}
