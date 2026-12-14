package com.ufc.analytics.config;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class PlatformController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/modules")
    public List<Map<String, Object>> modules() {
        return List.of(
                Map.of(
                        "id", "card-creator",
                        "name", "Criador de Cards",
                        "path", "/card-creator",
                        "enabled", true,
                        "description", "Modulo inicial para criacao e analise de cards UFC (em breve)."
                )
        );
    }
}
