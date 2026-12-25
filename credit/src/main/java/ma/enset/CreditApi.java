package ma.enset;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.security.SecureRandom;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Entity class Credit {
 @Id public String reference;
 public String owner, channel,status,reason;
 public BigDecimal amount;
 public int months;
 public Instant createdAt,decidedAt;
 @Column(unique=true) public String requestId;
 @Version public long version;
 protected Credit(){}
}
@Entity class Outbox {
 @Id public String id;
 public String reference;
 @Column(length=10000) public String payload;
 public Instant createdAt;
 public boolean published;
}
@Entity class Link {
 @Id public String owner;
 @Column(unique=true) public String telegramId;
 @Column(unique=true) public String code;
 public Instant expiresAt;
}
interface Credits extends JpaRepository<Credit,String>{
 List<Credit> findByOwnerOrderByCreatedAtDesc(String owner);
 Optional<Credit> findByRequestId(String requestId);
}
interface Outboxes extends JpaRepository<Outbox,String>{List<Outbox> findTop50ByPublishedFalseOrderByCreatedAtAsc();}
interface Links extends JpaRepository<Link,String>{Optional<Link> findByCode(String code);Optional<Link> findByTelegramId(String telegramId);}
record Deposit(BigDecimal amount,Integer months,String requestId){}
record Decision(String status,String reason){}
record BotDeposit(String telegramId,BigDecimal amount,Integer months,String requestId){}
record Association(String telegramId,String code){}
record CreditEvent(String eventId,String type,String reference,String owner,String status,String channel,Instant at,String reason){}
@Service class CreditService {
 final Credits credits;final Outboxes out;final Links links;final ObjectMapper json;
 CreditService(Credits c,Outboxes o,Links l,ObjectMapper j){credits=c;out=o;links=l;json=j;}
 static ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
 @Transactional public Credit deposit(String owner,String channel, Deposit d){
  if(d.amount()==null||d.amount().compareTo(BigDecimal.ZERO)<=0||d.amount().compareTo(new BigDecimal("10000000"))>0||d.months()==null||d.months()<1||d.months()>360||d.requestId()==null||!d.requestId().matches("[a-zA-Z0-9-]{8,80}")) throw error(HttpStatus.BAD_REQUEST,"Invalid fictional credit request");
  var old=credits.findByRequestId(d.requestId());
  if(old.isPresent()){var c=old.get();if(!c.owner.equals(owner)||c.amount.compareTo(d.amount())!=0||c.months!=d.months())throw error(HttpStatus.CONFLICT,"Request ID conflict");return c;}
  Credit c=new Credit();c.reference=UUID.randomUUID().toString();c.owner=owner;c.channel=channel;c.status="PENDING";c.amount=d.amount();c.months=d.months();c.createdAt=Instant.now();c.requestId=d.requestId();credits.save(c);event(c,"CREATED");return c;
 }
 @Transactional public Credit decision(String ref, Decision d){
  Credit c=credits.findById(ref).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Not found"));
  if(!c.status.equals("PENDING"))throw error(HttpStatus.CONFLICT,"Already decided");
  if(!Set.of("ACCEPTED","REFUSED").contains(d.status())||d.reason()==null||d.reason().isBlank()||d.reason().length()>500)throw error(HttpStatus.BAD_REQUEST,"Decision and reason required");
  c.status=d.status();c.reason=d.reason();c.decidedAt=Instant.now();credits.save(c);event(c,"DECIDED");return c;
 }
 void event(Credit c,String type){try{
  Outbox e=new Outbox();e.id=UUID.randomUUID().toString();e.reference=c.reference;e.createdAt=Instant.now();e.payload=json.writeValueAsString(new CreditEvent(e.id,type,c.reference,c.owner,c.status,c.channel,e.createdAt,c.reason));out.save(e);
 }catch(Exception e){throw new IllegalStateException(e);}}
 @Transactional public String code(String owner){
  Link l=links.findById(owner).orElseGet(Link::new); l.owner=owner;
  byte[] bytes=new byte[18];new SecureRandom().nextBytes(bytes);l.code=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);l.expiresAt=Instant.now().plusSeconds(300);links.save(l);return l.code;
 }
 @Transactional public void associate(Association a){
  if(a.code()==null||a.telegramId()==null||!a.telegramId().matches("[0-9]{1,20}"))throw error(HttpStatus.BAD_REQUEST,"Invalid link");
  Link l=links.findByCode(a.code()).orElseThrow(()->error(HttpStatus.BAD_REQUEST,"Invalid code"));
  if(l.expiresAt.isBefore(Instant.now()))throw error(HttpStatus.BAD_REQUEST,"Expired code");
  if(links.findByTelegramId(a.telegramId()).filter(x->!x.owner.equals(l.owner)).isPresent())throw error(HttpStatus.CONFLICT,"Already linked");
  l.telegramId=a.telegramId();l.code=null;l.expiresAt=null;links.save(l);
 }
 String telegramOwner(String id){return links.findByTelegramId(id).orElseThrow(()->error(HttpStatus.FORBIDDEN,"Link account first")).owner;}
}
@RestController class CreditApi {
 final CreditService s;CreditApi(CreditService s){this.s=s;}
 @PostMapping("/api/credits") Credit create(@AuthenticationPrincipal Jwt jwt,@RequestBody Deposit d){return s.deposit(jwt.getSubject(),"ANGULAR",d);}
 @GetMapping("/api/credits") List<Credit> mine(@AuthenticationPrincipal Jwt jwt){return s.credits.findByOwnerOrderByCreatedAtDesc(jwt.getSubject());}
 @GetMapping("/api/credits/{ref}") Credit one(@AuthenticationPrincipal Jwt jwt,@PathVariable String ref){return s.credits.findById(ref).filter(c->c.owner.equals(jwt.getSubject())).orElseThrow(()->CreditService.error(HttpStatus.NOT_FOUND,"Not found"));}
 @PostMapping("/api/link") Map<String,String> link(@AuthenticationPrincipal Jwt jwt){return Map.of("code",s.code(jwt.getSubject()));}
 @PostMapping("/api/bot/link") void associate(@RequestBody Association a){s.associate(a);}
 @PostMapping("/api/bot/credits") Credit bot(@RequestBody BotDeposit d){return s.deposit(s.telegramOwner(d.telegramId()),"TELEGRAM",new Deposit(d.amount(),d.months(),d.requestId()));}
 @GetMapping("/api/bot/credits/{id}") List<Credit> botStatus(@PathVariable String id){return s.credits.findByOwnerOrderByCreatedAtDesc(s.telegramOwner(id));}
 @GetMapping("/api/advisor/credits") List<Credit> all(){return s.credits.findAll();}
 @PutMapping("/api/advisor/credits/{ref}") Credit decide(@PathVariable String ref,@RequestBody Decision d){return s.decision(ref,d);}
 @GetMapping("/api/advisor/dashboard") Map<String,Object> dashboard(@RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to){
  var rows=s.credits.findAll().stream().filter(c->(from==null||!c.createdAt.isBefore(from))&&(to==null||!c.createdAt.isAfter(to))).toList();
  return Map.of("pending",rows.stream().filter(c->c.status.equals("PENDING")).count(),"accepted",rows.stream().filter(c->c.status.equals("ACCEPTED")).count(),"refused",rows.stream().filter(c->c.status.equals("REFUSED")).count(),"averageDecisionSeconds",rows.stream().filter(c->c.decidedAt!=null).mapToLong(c->Duration.between(c.createdAt,c.decidedAt).toSeconds()).average().orElse(0));
 }
}
@Service class Publisher {
 final Outboxes out;final KafkaTemplate<String,String> kafka;
 Publisher(Outboxes o,KafkaTemplate<String,String> k){out=o;kafka=k;}
 @Scheduled(fixedDelay=2000) public void publish(){for(Outbox e:out.findTop50ByPublishedFalseOrderByCreatedAtAsc()){try{kafka.send("credit-events",e.reference,e.payload).get(5,java.util.concurrent.TimeUnit.SECONDS);e.published=true;out.save(e);}catch(Exception ex){break;}}}
}
