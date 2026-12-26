# Plano de Features — UFC Analytics

Planejado em 2026-12-25. Nada implementado ainda; ordem sugerida no fim.

## 1. Modo Noite de Luta ao vivo
**Objetivo:** tela fullscreen pra abrir no sábado do evento.
- Rota `/live` (ou botão em Próximas Lutas/Palpites no dia do evento).
- Mostra: evento, luta atual em destaque (fotos grandes, VS), próxima luta, lista do card com status (aguardando / ao vivo / encerrada + método/round).
- Teus palpites ao lado de cada luta, marcando acerto/erro conforme o resultado entra; placar da noite (acertos, pontos por método/round).
- Fonte: sincronização ESPN já existente (`UfcLiveSyncService` / upcoming sync) com polling a cada 60s durante o evento; resultado grava em `FightRecord` e fecha o palpite.
- Backend: endpoint `GET /api/v1/live/today` (evento do dia + lutas + palpites + placar). Frontend: página nova com tema preto/vermelho-azul, sem sidebar.
- Esforço: médio. Depende de: resultado ao vivo confiável na ESPN.

## 2. Placar dos palpites
**Objetivo:** ver evolução como palpiteiro.
- Nova aba/seção em Palpites: % de acerto geral, por método, por round, por categoria, por confiança; streak atual e recorde; últimos 20 palpites resolvidos.
- Gráfico simples de acerto por evento (barras) e "teus melhores palpites" (zebra acertada = mais pontos).
- Backend: `GET /api/v1/predictions/stats` agregando `FightPrediction` x resultado real; precisa ligar palpite ao resultado quando a luta acontece (mesmo mecanismo do item 1).
- Esforço: pequeno-médio. Reaproveita dados existentes.

## 5. Validador de card (nota 0–100)
**Objetivo:** feedback instantâneo ao montar card no Criador.
- Painel no Criador de Cards com nota geral e sub-notas: força do main event, equilíbrio das lutas (diferença de ranking/cartel), variedade de categorias, lutas de cinturão, tempo estimado de transmissão, lutadores repetidos/inativos (alerta).
- Cada item com explicação curta e sugestão ("troca o co-main por um top 5").
- Tudo calculado no frontend a partir do card em edição (sem backend novo), reusando rankings/status já carregados.
- Esforço: pequeno. Alto retorno visual.

## 7. Linha do tempo do cinturão
**Objetivo:** história de cada categoria.
- Rota `/belts` com seletor de categoria; linha vertical: campeão, período do reinado (dias), defesas, de quem tirou / pra quem perdeu, foto.
- Dados: lutas de cinturão já estão no histórico (`titleFight`); derivar reinados no backend `GET /api/v1/belts/{division}` ordenando lutas titulares. Onde faltar dado antigo, mostrar o que houver sem inventar.
- Esforço: médio (qualidade dos dados antigos é o risco).

## 8. Página do lutador completa
**Objetivo:** clicar em qualquer nome abre o perfil.
- Rota `/fighters/:publicId`: foto grande, cartel, físico, ranking/status, últimas lutas (deduplicadas), gráficos de evolução/valências (serviços já existem), próximas lutas, botão favoritar (item novo abaixo) e "comparar" futuro.
- Links clicáveis em: Criador de Cards, Rankings, Próximas Lutas, Palpites, Eventos Anteriores.
- Backend: reaproveita `AthleteProfileDto` + valências/evolução existentes.
- Esforço: médio.

## 10. Alertas
**Objetivo:** não perder nada dos teus lutadores/eventos.
- Central de alertas no topo (sino com contador): lutador favorito entrou num card, mudou de ranking/status, evento com palpite teu em 24h, resultado de luta de favorito.
- Geração: job/checagem ao sincronizar upcoming/rankings comparando com estado anterior; tabela `alert` simples (tipo, texto, lido, data).
- Sem push externo no início — só dentro do site. Depois, se quiser, e-mail/WhatsApp via Muse.
- Esforço: médio. Depende de favoritos (abaixo) pra valer a pena.

## Novo: Lutadores favoritos
- Botão estrela em listas e na página do lutador; página/seção "Meus Lutadores" com próximos compromissos, última luta e ranking.
- Backend: tabela `favorite_athlete` (athlete_id, created_at) + CRUD simples. Sem login = favoritos locais do sistema (uso pessoal).
- Alimenta os alertas (item 10) e um filtro "só favoritos" no Criador de Cards.
- Esforço: pequeno.

## Novo: Lutas mais aguardadas de 2027
- Página `/most-wanted-2027`: tu monta tua lista de dream matchups pra 2027 (lutador A x B, categoria, por que quer ver, nível de hype 1–5), ordena por arrastar, marca se foi anunciada/aconteceu.
- Integra com Criador de Cards: botão "virar card" joga as lutas da lista num card novo; e com alertas: se uma luta aguardada for anunciada de verdade, alerta dispara.
- Backend: tabela `wishlist_fight` (a_id, b_id, hype, note, status: SONHO/ANUNCIADA/ACONTECEU).
- Esforço: pequeno-médio. Diversão garantida.

## Ordem sugerida de implementação
1. Favoritos (base pros alertas) — pequeno
2. Validador de card (5) — pequeno, impacto imediato no Criador
3. Página do lutador (8) — médio, amarra o site inteiro
4. Placar dos palpites (2) — pequeno-médio
5. Lutas mais aguardadas 2027 — pequeno-médio
6. Linha do tempo do cinturão (7) — médio
7. Alertas (10) — médio
8. Modo Noite de Luta (1) — médio, fechar com chave de ouro num sábado de evento
