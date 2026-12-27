package tn.esprit.irrigation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "irrigation.seed.enabled=false")
@ActiveProfiles("test")
class IrrigationServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
