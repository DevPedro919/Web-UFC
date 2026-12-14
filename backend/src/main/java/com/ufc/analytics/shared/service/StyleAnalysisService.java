package com.ufc.analytics.shared.service;

import com.ufc.analytics.api.v1.dto.ValenceDto;
import com.ufc.analytics.shared.domain.Athlete;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Classifies predominant fighting styles and evaluates stylistic matchup dynamics (RF-14).
 */
@Service
public class StyleAnalysisService {

    public StyleProfile classify(Athlete a, ValenceDto v) {
        if (v == null || (v.boxing() == null && v.wrestling() == null && v.jiuJitsu() == null)) {
            String declared = (a.getFightingStyle() != null && !a.getFightingStyle().isBlank())
                    ? a.getFightingStyle() : "Indisponível (dados insuficientes)";
            return new StyleProfile(declared, null, "Sem valências calculadas para detalhar perfil.");
        }

        int striking = Math.max(nz(v.boxing()), nz(v.muayThai()));
        int wrestling = nz(v.wrestling());
        int bjj = nz(v.jiuJitsu());

        String primary;
        String secondary = null;

        if (Math.abs(striking - wrestling) <= 8 && Math.abs(striking - bjj) <= 10 && striking >= 60) {
            primary = "All-Rounder";
            secondary = striking >= wrestling ? "Striker" : "Grappler";
        } else if (striking >= wrestling && striking >= bjj) {
            primary = nz(v.muayThai()) > nz(v.boxing()) ? "Muay Thai / Kickboxer" : "Boxer / Striker";
            if (wrestling >= 60) secondary = "Wrestler";
            else if (bjj >= 60) secondary = "Jiu-Jitsu";
        } else if (wrestling >= bjj) {
            primary = "Wrestler / Control";
            if (bjj >= 65) secondary = "Grappler";
            else if (striking >= 60) secondary = "Striker";
        } else {
            primary = "Jiu-Jitsu / Finalizador";
            if (wrestling >= 60) secondary = "Wrestler";
            else if (striking >= 60) secondary = "Striker";
        }

        String summary = String.format("Estilo predominante %s (trocação %d, wrestling %d, jiu-jitsu %d).",
                primary, striking, wrestling, bjj);
        return new StyleProfile(primary, secondary, summary);
    }

    public StyleInteraction interact(Athlete a, ValenceDto va, Athlete b, ValenceDto vb) {
        StyleProfile pa = classify(a, va);
        StyleProfile pb = classify(b, vb);
        List<String> dynamics = new ArrayList<>();

        boolean aStriker = pa.primary().contains("Striker") || pa.primary().contains("Boxer") || pa.primary().contains("Muay");
        boolean bStriker = pb.primary().contains("Striker") || pb.primary().contains("Boxer") || pb.primary().contains("Muay");
        boolean aGrappler = pa.primary().contains("Wrestler") || pa.primary().contains("Jiu-Jitsu");
        boolean bGrappler = pb.primary().contains("Wrestler") || pb.primary().contains("Jiu-Jitsu");

        String matchupType;
        if (aStriker && bStriker) {
            matchupType = "Duelo na trocação";
            dynamics.add("Ambos priorizam a luta em pé; precisão, volume e poder de nocaute tendem a definir o ritmo.");
        } else if (aGrappler && bGrappler) {
            matchupType = "Duelo de grappling / wrestling";
            dynamics.add("Confronto entre especialistas de chão e quedas; defesa de quedas e transições podem neutralizar o jogo principal.");
        } else if ((aStriker && bGrappler) || (bStriker && aGrappler)) {
            matchupType = "Clássico Striker vs Grappler";
            Athlete striker = aStriker ? a : b;
            Athlete grappler = aGrappler ? a : b;
            ValenceDto vs = aStriker ? va : vb;
            int tdd = vs != null && vs.takedownDefense() != null ? vs.takedownDefense() : 50;
            dynamics.add(String.format("%s busca manter a distância em pé (defesa de quedas estimada: %d/100) contra as entradas de %s.",
                    striker.getName(), tdd, grappler.getName()));
        } else {
            matchupType = "Confronto híbrido / versátil";
            dynamics.add("Ao menos um atleta combina múltiplas áreas, permitindo alternar trocação e quedas conforme o round.");
        }

        return new StyleInteraction(pa, pb, matchupType, dynamics);
    }

    private int nz(Integer v) { return v == null ? 0 : v; }

    public record StyleProfile(String primary, String secondary, String summary) {}
    public record StyleInteraction(StyleProfile athleteA, StyleProfile athleteB, String matchupType, List<String> dynamics) {}
}
