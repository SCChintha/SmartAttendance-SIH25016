package com.smartattend.realtime;

import com.smartattend.config.AppProperties;
import com.smartattend.security.JwtService;
import com.smartattend.security.UserPrincipal;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final AppProperties properties;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public WebSocketConfig(AppProperties properties,
                           JwtService jwtService,
                           UserRepository userRepository) {
        this.properties = properties;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = properties.getCors().getAllowedOriginList().toArray(String[]::new);
        registry.addEndpoint("/ws")
                .setAllowedOrigins(origins)
                .withSockJS();
        registry.addEndpoint("/ws")
                .setAllowedOrigins(origins);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String rawHeader = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
                    if (rawHeader == null || rawHeader.isBlank()) {
                        rawHeader = accessor.getFirstNativeHeader("token");
                    }
                    if (rawHeader == null || rawHeader.isBlank()) {
                        throw new IllegalArgumentException("Missing Authorization header on STOMP CONNECT");
                    }
                    String token = rawHeader.startsWith("Bearer ") ? rawHeader.substring(7).trim() : rawHeader.trim();
                    JwtService.ParsedToken parsed = jwtService.parseAccessToken(token);
                    User user = userRepository.findById(parsed.userId())
                            .filter(u -> u.getStatus() != UserStatus.DISABLED)
                            .orElseThrow(() -> new IllegalArgumentException("User not active"));
                    UserPrincipal principal = new UserPrincipal(user);
                    accessor.setUser(new UsernamePasswordAuthenticationToken(
                            principal, null, principal.getAuthorities()));
                }
                return message;
            }
        });
    }
}
