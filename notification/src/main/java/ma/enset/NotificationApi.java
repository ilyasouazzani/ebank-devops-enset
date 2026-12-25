package ma.enset;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
@Entity class Notice {
 @Id public String eventId;
 public String owner,reference,status,reason;
 public Instant at;
}
interface Notices extends JpaRepository<Notice,String>{List<Notice> findByOwnerOrderByAtDesc(String owner);}
record CreditEvent(String eventId,String type,String reference,String owner,String status,String channel,Instant at,String reason){}
@RestController class NotificationApi {
 final Notices repo;final ObjectMapper json;NotificationApi(Notices r,ObjectMapper j){repo=r;json=j;}
 @KafkaListener(topics="credit-events") @Transactional public void consume(String payload)throws Exception{
  CreditEvent e=json.readValue(payload,CreditEvent.class);
  if(!"DECIDED".equals(e.type())||repo.existsById(e.eventId()))return;
  Notice n=new Notice();n.eventId=e.eventId();n.owner=e.owner();n.reference=e.reference();n.status=e.status();n.reason=e.reason();n.at=e.at();repo.save(n);
 }
 @GetMapping("/api/notifications") List<Notice> list(@AuthenticationPrincipal Jwt jwt){return repo.findByOwnerOrderByAtDesc(jwt.getSubject());}
}
