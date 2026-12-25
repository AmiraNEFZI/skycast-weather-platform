package tn.esprit.airqualityuvservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.airqualityuvservice.client.dto.VilleDto;

@FeignClient(name = "ms1")
public interface LocationClient {

    @GetMapping("/cities/{cityId}")
    VilleDto findById(
            @PathVariable("cityId") Long cityId
    );
}