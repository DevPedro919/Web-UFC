package com.ufc.analytics.modules.cardcreator.api;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/card-creator")
public class CardCreatorController {

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "module", "card-creator",
                "status", "placeholder",
                "message", "Modulo Criador de Cards pronto para implementacao futura."
        );
    }
}
