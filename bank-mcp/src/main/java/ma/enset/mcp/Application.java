package ma.enset.mcp;

import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.http.MediaType;
import java.util.Map;
import java.math.BigDecimal;

@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    ToolCallbackProvider bankToolCallbacks(
            @Value("${bank.gateway-url}") String gateway,
            @Value("${credit.service-url:http://127.0.0.1:8091}") String creditUrl,
            @Value("${credit.token-url:http://localhost:8089/realms/ebank/protocol/openid-connect/token}") String tokenUrl,
            @Value("${CREDIT_BOT_SECRET}") String secret,
            RestClient.Builder builder) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(4500);
        var rest = builder.baseUrl(gateway).requestFactory(factory).build();
        return ToolCallbackProvider.from(ToolCallbacks.from(new BankTools(rest), new CreditTools(creditUrl, tokenUrl, secret)));
    }

    static class CreditTools {
        private final RestClient api;
        private final String tokenUrl, secret;
        CreditTools(String url, String tokenUrl, String secret) {
            this.api=RestClient.builder().baseUrl(url).build();this.tokenUrl=tokenUrl;this.secret=secret;
        }
        private String token() {
            var form=new LinkedMultiValueMap<String,String>();
            form.add("grant_type","client_credentials");form.add("client_id","bot-demo");form.add("client_secret",secret);
            var body=RestClient.create().post().uri(tokenUrl).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(Map.class);
            if(body==null||body.get("access_token")==null) throw new IllegalStateException("Token indisponible");
            return body.get("access_token").toString();
        }
        @Tool(name="demo_credit_link",description="Associe une identité de démonstration avec un code à usage unique.")
        public String link(String telegramId,String code) {
            api.post().uri("/api/bot/link").headers(h->h.setBearerAuth(token())).body(Map.of("telegramId",telegramId,"code",code)).retrieve().toBodilessEntity();
            return "{\"linked\":true}";
        }
        @Tool(name="demo_credit_confirmed",description="Enregistre seulement une demande fictive explicitement confirmée dans le simulateur.")
        public String confirmed(String telegramId,BigDecimal amount,int months,String requestId) {
            return api.post().uri("/api/bot/credits").headers(h->h.setBearerAuth(token()))
                .body(Map.of("telegramId",telegramId,"amount",amount,"months",months,"requestId",requestId)).retrieve().body(String.class);
        }
        @Tool(name="demo_credit_status",description="Consulte les demandes fictives de l'identité associée.")
        public String status(String telegramId) {
            return api.get().uri("/api/bot/credits/{id}",telegramId).headers(h->h.setBearerAuth(token())).retrieve().body(String.class);
        }
    }
    static class BankTools {
        private final RestClient rest;

        BankTools(RestClient rest) { this.rest = rest; }

        @Tool(name = "list_customers", description = "Liste les clients fictifs de la banque de démonstration.")
        public String listCustomers() { return get("/customers"); }

        @Tool(name = "find_customer", description = "Consulte un client fictif par son identifiant numérique.")
        public String findCustomer(@ToolParam(description = "Identifiant du client") long id) {
            if (id < 1) return "{\"error\":\"Identifiant invalide\"}";
            return get("/customers/{id}", id);
        }

        @Tool(name = "find_account", description = "Consulte un compte fictif, par exemple ACC-001.")
        public String findAccount(@ToolParam(description = "Identifiant de compte, format ACC-001") String id) {
            if (id == null || !id.matches("ACC-[0-9]{3}")) return "{\"error\":\"Format de compte invalide\"}";
            return get("/accounts/{id}", id);
        }

        private String get(String uri, Object... args) {
            try {
                return rest.get().uri(uri, args).retrieve().body(String.class);
            } catch (HttpClientErrorException.NotFound ex) {
                return "{\"error\":\"Ressource introuvable\"}";
            } catch (RestClientException ex) {
                return "{\"error\":\"Service temporairement indisponible\"}";
            }
        }
    }
}
