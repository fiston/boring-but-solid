package com.boringbutsolid.chat.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Boring But Solid Chat API",
                version = "1.0.0",
                description = """
                        Private 1:1 chat backend with real-time messaging.

                        ## Features
                        - Private 1:1 conversations
                        - Real-time messaging via WebSocket/STOMP
                        - JWT authentication with refresh tokens
                        - Permanent conversation closing
                        - Admin transcript export
                        - Rate limiting
                        - Audit logging

                        ## WebSocket Connection
                        Connect to `/ws` with the Authorization header containing your JWT token.

                        ### STOMP Destinations
                        - Subscribe: `/topic/conversation.{conversationId}`
                        - Send: `/app/chat.send`
                        - Close: `/app/chat.close`
                        - Errors: `/user/queue/errors`
                        """,
                contact = @Contact(
                        name = "API Support",
                        email = "support@boringbutsolid.com"
                )
        ),
        servers = {
                @Server(url = "http://localhost:8080", description = "Local development server")
        }
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "JWT access token. Obtain from /api/auth/login endpoint."
)
public class OpenApiConfig {
}
