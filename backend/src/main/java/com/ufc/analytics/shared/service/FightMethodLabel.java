package com.ufc.analytics.shared.service;

import com.ufc.analytics.shared.domain.enums.FightMethod;

public final class FightMethodLabel {
    private FightMethodLabel() {}
    public static String toPt(FightMethod m) {
        if (m == null) return "Não informado";
        return switch (m) {
            case KNOCKOUT -> "Nocaute (KO)";
            case TECHNICAL_KNOCKOUT -> "Nocaute técnico (TKO/KO)";
            case SUBMISSION -> "Finalização";
            case DECISION_UNANIMOUS -> "Decisão unânime";
            case DECISION_SPLIT -> "Decisão dividida";
            case DECISION_MAJORITY -> "Decisão majoritária";
            case DRAW -> "Empate";
            case NO_CONTEST -> "Sem resultado (No Contest)";
            case DISQUALIFICATION -> "Desqualificação";
            case OTHER -> "Outro método";
        };
    }

    public static FightMethod fromUfcStats(String raw) {
        if (raw == null) return FightMethod.OTHER;
        String s = raw.trim().toUpperCase();
        if (s.startsWith("KO/TKO") || s.contains("TKO") || s.contains("KO")) return FightMethod.TECHNICAL_KNOCKOUT;
        if (s.startsWith("SUB")) return FightMethod.SUBMISSION;
        if (s.contains("UNANIMOUS")) return FightMethod.DECISION_UNANIMOUS;
        if (s.contains("SPLIT")) return FightMethod.DECISION_SPLIT;
        if (s.contains("MAJORITY")) return FightMethod.DECISION_MAJORITY;
        if (s.contains("DQ")) return FightMethod.DISQUALIFICATION;
        if (s.contains("COULD NOT CONTINUE") || s.contains("NC") || s.contains("NO CONTEST") || s.contains("OVERTURNED")) return FightMethod.NO_CONTEST;
        if (s.contains("DRAW")) return FightMethod.DRAW;
        if (s.contains("DECISION")) return FightMethod.DECISION_UNANIMOUS;
        return FightMethod.OTHER;
    }
}
