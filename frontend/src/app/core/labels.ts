/** Human-readable PT-BR labels for every technical enum shown on screen. */
const LABELS: Record<string, string> = {
  // Métodos de vitória / palpites
  KO_TKO: 'Nocaute (KO/TKO)', KNOCKOUT: 'Nocaute', TECHNICAL_KNOCKOUT: 'Nocaute técnico',
  SUBMISSION: 'Finalização', DECISION: 'Decisão dos juízes',
  DECISION_UNANIMOUS: 'Decisão unânime', DECISION_SPLIT: 'Decisão dividida',
  DECISION_MAJORITY: 'Decisão majoritária', DQ: 'Desclassificação',
  // Resultados
  WIN: 'Vitória', LOSS: 'Derrota', DRAW: 'Empate', NO_CONTEST: 'Sem resultado (NC)',
  // Status do lutador
  ACTIVE: 'Ativo no UFC', RELEASED: 'Demitido / Não contratado',
  INACTIVE: 'Inativo', RETIRED: 'Aposentado',
  // Confiança do palpite
  LOW: 'Baixa', MEDIUM: 'Média', HIGH: 'Alta',
  // Wishlist
  SONHO: 'Sonho', ANUNCIADA: 'Anunciada', ACONTECEU: 'Aconteceu',
  // Placar
  ACERTOU: 'Acertou', ERROU: 'Errou', PENDENTE: 'Pendente',
  AGUARDANDO_RESULTADO: 'Aguardando resultado',
  // Tipos de evento
  FIGHT_NIGHT: 'Fight Night', NUMBERED: 'Evento numerado', PPV: 'Evento numerado',
};

export function label(value?: string | null): string {
  if (!value) return '';
  const key = String(value).trim().toUpperCase();
  if (LABELS[key]) return LABELS[key];
  // Fallback bonito: KO_TKO -> Ko Tko (nunca mostra código cru com underscore)
  return key.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}
