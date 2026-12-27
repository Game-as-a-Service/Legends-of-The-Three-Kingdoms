package com.gaas.threeKingdoms.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * 同一局的請求一個一個處理。
 * <p>
 * 每個請求都是「讀出整局 → 修改 → 存回整局」。兩個人同時操作（一起選將、一起放棄無懈可擊）時，
 * 兩邊讀到同一份舊資料，後存的會蓋掉先存的，其中一人的操作就消失了，整局會等不到他而卡住。
 * 鎖包住整個請求（含 websocket 推播），所以推播順序也和存檔順序一致。
 * <p>
 * 只在單一後端程序內有效；若之後要同時跑多個後端，需要改用資料庫的版本檢查。
 */
@Component
public class GameRequestLockFilter extends OncePerRequestFilter {

    private static final Pattern GAME_PATH = Pattern.compile("^/api/(?:debug/)?games/([^/]+)");
    /** 固定數量的鎖，用 gameId 分配：不同局幾乎不會互等，也不會隨局數增加而佔用記憶體。 */
    private static final int LOCK_COUNT = 64;

    private final ReentrantLock[] locks = IntStream.range(0, LOCK_COUNT)
            .mapToObj(i -> new ReentrantLock(true)).toArray(ReentrantLock[]::new);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Matcher matcher = GAME_PATH.matcher(request.getRequestURI());
        if (!matcher.find()) {
            chain.doFilter(request, response);
            return;
        }
        ReentrantLock lock = locks[Math.floorMod(matcher.group(1).hashCode(), LOCK_COUNT)];
        lock.lock();
        try {
            chain.doFilter(request, response);
        } finally {
            lock.unlock();
        }
    }
}
