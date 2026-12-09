package online.shop.Controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lightweight health endpoint. Deliberately does NOT query the database, so pinging it
 *  keeps the server awake without waking the (scale-to-zero) database. */
@RestController
public class PingController {

    @GetMapping("/api/ping")
    public String ping() {
        return "ok";
    }
}
