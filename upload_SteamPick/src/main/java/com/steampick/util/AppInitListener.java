package com.steampick.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

// 서버 시작 시 모든 JSP 에서 쓰는 값을 application 영역에 저장
//  ${exchangeRate} : 푸터·목록의 "1달러 = 1,380원 기준" 안내
//  ${assetVersion} : CSS/JS 주소 뒤에 붙이는 값 (서버를 재시작하면 바뀌어서 브라우저가 예전 파일을 캐시에서 쓰지 않음)
@WebListener
public class AppInitListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent sce) {
        sce.getServletContext().setAttribute("exchangeRate", AppConfig.exchangeRate().intValue());
        sce.getServletContext().setAttribute("assetVersion", Long.toString(System.currentTimeMillis(), 36));
    }
}
