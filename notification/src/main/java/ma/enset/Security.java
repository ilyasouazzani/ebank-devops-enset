package ma.enset;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
@Configuration class Security {
 @Bean SecurityFilterChain filter(HttpSecurity h) throws Exception {
  JwtAuthenticationConverter converter=new JwtAuthenticationConverter();
  converter.setJwtGrantedAuthoritiesConverter(jwt -> {
   Map<String,Object> realm=jwt.getClaimAsMap("realm_access");
   Collection<?> roles=realm==null?List.of():(Collection<?>)realm.getOrDefault("roles",List.of());
   return roles.stream().map(r->(GrantedAuthority)new SimpleGrantedAuthority("ROLE_"+r)).toList();
  });
  return h.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
    .authorizeHttpRequests(a->a.requestMatchers("/api/bot/**").hasRole("BOT").requestMatchers("/api/advisor/**").hasRole("CONSEILLER").requestMatchers("/api/**").hasRole("CLIENT").anyRequest().denyAll())
    .oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(converter))).build();
 }
}
