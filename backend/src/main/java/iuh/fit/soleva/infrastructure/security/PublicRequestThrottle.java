package iuh.fit.soleva.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;

/** Bounded, per-instance IP throttle for public form submissions. */
@Component @Order(Ordered.HIGHEST_PRECEDENCE+20)
public class PublicRequestThrottle extends OncePerRequestFilter {
    private record Window(long minute,int count) { }
    private final Map<String,Window> windows=new ConcurrentHashMap<>();
    private final Clock clock;
    private final ObjectMapper mapper;
    private final boolean enabled;
    public PublicRequestThrottle(org.springframework.beans.factory.ObjectProvider<Clock> clock,ObjectMapper mapper,@Value("${soleva.throttle.enabled:true}") boolean enabled) { this.clock=clock.getIfAvailable(Clock::systemUTC); this.mapper=mapper; this.enabled=enabled; }
    @Override protected boolean shouldNotFilter(HttpServletRequest r) {
        return !enabled || !"POST".equals(r.getMethod()) || !Set.of("/api/v1/contact-messages","/api/v1/newsletter/subscriptions","/api/v1/auth/register","/api/v1/auth/login").contains(r.getRequestURI());
    }
    @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain chain) throws ServletException,IOException {
        long minute=clock.instant().getEpochSecond()/60;
        if(windows.size()>=10000) windows.entrySet().removeIf(e -> e.getValue().minute()<minute);
        String key=r.getRemoteAddr()+":"+r.getRequestURI();
        if(windows.size()>=10000 && !windows.containsKey(key)) { reject(s); return; }
        Window window=windows.compute(key,(k,old) -> new Window(minute,old==null || old.minute()!=minute ? 1 : old.count()+1));
        if(window.count()>20) { reject(s); return; }
        chain.doFilter(r,s);
    }
    private void reject(HttpServletResponse s) throws IOException {
        s.setStatus(429); s.setHeader("Retry-After","60"); s.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(s.getOutputStream(),Map.of("code","RATE_LIMIT","message","Quá nhiều yêu cầu, vui lòng thử lại sau một phút"));
    }
}
