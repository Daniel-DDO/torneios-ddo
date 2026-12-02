package com.ddo.torneios.service;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.model.*;
import com.ddo.torneios.repository.*;
import com.ddo.torneios.service.gerador.GeradorPartidasService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Orquestra a fase de grupos: definição dos grupos (sorteio/manual), leitura da tela,
 * lançamento/desfazer de resultados e ranking geral.
 */
@Service
@RequiredArgsConstructor
public class FaseGruposService {

    private static final int TAMANHO_MINIMO_GRUPO = 3;
    private static final int TAMANHO_MAXIMO_GRUPO = 4;

    private final FaseTorneioRepository faseRepository;
    private final ParticipacaoFaseRepository participacaoRepository;
    private final PartidaRepository partidaRepository;
    private final ClassificacaoService classificacaoService;
    private final ClassificacaoGruposService classificacaoGruposService;
    private final GeradorPartidasService geradorPartidasService;

    // ------------------------------------------------------------------
    // Definição dos grupos
    // ------------------------------------------------------------------

    @Transactional
    public void configurarGrupos(String faseId, ConfigurarGruposRequestDTO req) {
        FaseTorneio fase = buscarFaseDeGrupos(faseId);

        if (partidaRepository.existsByFaseAndRealizadaTrue(fase)) {
            throw new IllegalStateException(
                    "Esta fase já possui partidas com resultado. Desfaça os resultados antes de redefinir os grupos.");
        }

        List<ParticipacaoFase> participantes = new ArrayList<>(fase.getParticipacoes());
        if (participantes.size() < TAMANHO_MINIMO_GRUPO) {
            throw new IllegalArgumentException("São necessários ao menos 3 participantes para formar grupos.");
        }

        Map<String, String> grupoPorParticipacao = req.modo() == ConfigurarGruposRequestDTO.Modo.SORTEIO
                ? sortear(participantes, req.quantidadeGrupos())
                : validarManual(participantes, req.atribuicoes());

        // grupos mudaram: as partidas antigas (se existirem) perdem o sentido
        geradorPartidasService.limparGeracoesAnteriores(fase);
        partidaRepository.flush();

        for (ParticipacaoFase p : participantes) {
            p.setGrupo(grupoPorParticipacao.get(p.getId()));
        }
        participacaoRepository.saveAll(participantes);
    }

    private Map<String, String> sortear(List<ParticipacaoFase> participantes, Integer quantidadeGrupos) {
        int n = participantes.size();
        int qtd = definirQuantidadeGrupos(n, quantidadeGrupos);

        List<ParticipacaoFase> embaralhados = new ArrayList<>(participantes);
        Collections.shuffle(embaralhados);

        int base = n / qtd;
        int resto = n % qtd;
        int indice = 0;

        Map<String, String> resultado = new HashMap<>();
        for (int g = 0; g < qtd; g++) {
            int tamanho = base + (g < resto ? 1 : 0);
            String letra = nomeGrupo(g);
            for (int k = 0; k < tamanho; k++) {
                resultado.put(embaralhados.get(indice++).getId(), letra);
            }
        }
        return resultado;
    }

    private int definirQuantidadeGrupos(int n, Integer solicitado) {
        int qtd = (solicitado != null && solicitado > 0) ? solicitado : (int) Math.ceil(n / 4.0);
        int base = n / qtd;
        int maior = (int) Math.ceil((double) n / qtd);

        if (base < TAMANHO_MINIMO_GRUPO || maior > TAMANHO_MAXIMO_GRUPO) {
            throw new IllegalArgumentException(String.format(
                    "Não é possível dividir %d participantes em %d grupo(s) de %d a %d jogadores.",
                    n, qtd, TAMANHO_MINIMO_GRUPO, TAMANHO_MAXIMO_GRUPO));
        }
        return qtd;
    }

    private Map<String, String> validarManual(List<ParticipacaoFase> participantes, Map<String, String> atribuicoes) {
        if (atribuicoes == null || atribuicoes.isEmpty()) {
            throw new IllegalArgumentException("Informe o grupo de cada participante.");
        }

        Set<String> idsValidos = participantes.stream().map(ParticipacaoFase::getId).collect(Collectors.toSet());
        for (String id : atribuicoes.keySet()) {
            if (!idsValidos.contains(id)) {
                throw new IllegalArgumentException("Participação não pertence a esta fase: " + id);
            }
        }

        Map<String, String> resultado = new HashMap<>();
        Map<String, Integer> contagem = new TreeMap<>();

        for (ParticipacaoFase p : participantes) {
            String letra = atribuicoes.get(p.getId());
            if (letra == null || letra.isBlank()) {
                throw new IllegalArgumentException("Há participantes sem grupo definido.");
            }
            letra = letra.trim().toUpperCase();
            if (!letra.matches("[A-Z]")) {
                throw new IllegalArgumentException("Nome de grupo inválido: " + letra + ". Use uma letra de A a Z.");
            }
            resultado.put(p.getId(), letra);
            contagem.merge(letra, 1, Integer::sum);
        }

        contagem.forEach((letra, qtd) -> {
            if (qtd < TAMANHO_MINIMO_GRUPO || qtd > TAMANHO_MAXIMO_GRUPO) {
                throw new IllegalArgumentException(String.format(
                        "O grupo %s ficou com %d jogador(es). Cada grupo deve ter de %d a %d.",
                        letra, qtd, TAMANHO_MINIMO_GRUPO, TAMANHO_MAXIMO_GRUPO));
            }
        });

        return resultado;
    }

    // ------------------------------------------------------------------
    // Leitura
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public FaseGruposDTO obterFaseGrupos(String faseId) {
        FaseTorneio fase = buscarFaseDeGrupos(faseId);

        Map<String, List<LinhaClassificacaoGrupoDTO>> classificacao = classificacaoGruposService.calcularPorGrupo(fase);

        Map<String, ParticipacaoClassificacaoProjection> porJogadorClube = new HashMap<>();
        for (ParticipacaoClassificacaoProjection p : participacaoRepository.buscarDadosClassificacao(faseId)) {
            porJogadorClube.put(p.jogadorClubeId(), p);
        }

        List<PartidaRepository.PartidaGrupoProjection> partidas = partidaRepository.buscarPartidasDeGrupos(faseId);
        Map<String, List<FaseGruposDTO.PartidaGrupoDTO>> partidasPorGrupo = new HashMap<>();

        for (PartidaRepository.PartidaGrupoProjection p : partidas) {
            if (p.getGrupo() == null) continue;

            ParticipacaoClassificacaoProjection m = porJogadorClube.get(p.getMandanteId());
            ParticipacaoClassificacaoProjection v = porJogadorClube.get(p.getVisitanteId());

            partidasPorGrupo.computeIfAbsent(p.getGrupo(), k -> new ArrayList<>()).add(
                    new FaseGruposDTO.PartidaGrupoDTO(
                            p.getId(),
                            p.getRodada() != null ? p.getRodada() : 0,
                            p.getMandanteId(),
                            m != null ? m.nomeJogador() : "?",
                            m != null ? m.nomeClube() : "",
                            p.getVisitanteId(),
                            v != null ? v.nomeJogador() : "?",
                            v != null ? v.nomeClube() : "",
                            p.getGolsMandante(),
                            p.getGolsVisitante(),
                            Boolean.TRUE.equals(p.getRealizada()),
                            Boolean.TRUE.equals(p.getWo()),
                            Boolean.TRUE.equals(p.getAnulada())
                    ));
        }

        List<FaseGruposDTO.GrupoDTO> grupos = new ArrayList<>();
        classificacao.forEach((nome, linhas) -> grupos.add(new FaseGruposDTO.GrupoDTO(
                nome, linhas, partidasPorGrupo.getOrDefault(nome, List.of()))));

        return new FaseGruposDTO(
                faseId,
                Boolean.TRUE.equals(fase.getTemJogoVolta()),
                !grupos.isEmpty(),
                !partidas.isEmpty(),
                grupos);
    }

    @Transactional(readOnly = true)
    public List<LinhaClassificacaoGrupoDTO> rankingGeral(String faseId, int classificadosPorGrupo) {
        FaseTorneio fase = buscarFaseDeGrupos(faseId);
        return classificacaoGruposService.rankingGeral(fase, classificadosPorGrupo);
    }

    // ------------------------------------------------------------------
    // Resultados
    // ------------------------------------------------------------------

    @Transactional
    public void registrarResultado(String faseId, String partidaId, ResultadoPartidaGrupoRequestDTO req) {
        Partida partida = buscarPartidaDeGrupo(faseId, partidaId);

        PartidaDTO dto = new PartidaDTO(
                partida.getId(),
                faseId,
                null, null, null, null, null, null, null, null, null,
                req.golsMandante(),
                req.golsVisitante(),
                true,
                req.wo(),
                false,
                false,
                null,
                null,
                null,
                zeroSeNulo(req.cartoesAmarelosMandante()),
                zeroSeNulo(req.cartoesVermelhosMandante()),
                zeroSeNulo(req.cartoesAmarelosVisitante()),
                zeroSeNulo(req.cartoesVermelhosVisitante()),
                null,
                null,
                TipoPartida.FASE_DE_GRUPOS.name(),
                null,
                null,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null,
                null,
                false,
                null,
                null
        );

        classificacaoService.registrarResultado(dto);
    }

    @Transactional
    public void desfazerResultado(String faseId, String partidaId) {
        buscarPartidaDeGrupo(faseId, partidaId);
        classificacaoService.desfazerResultado(partidaId);
    }

    // ------------------------------------------------------------------
    // Auxiliares
    // ------------------------------------------------------------------

    private FaseTorneio buscarFaseDeGrupos(String faseId) {
        FaseTorneio fase = faseRepository.findById(faseId)
                .orElseThrow(() -> new IllegalArgumentException("Fase não encontrada"));
        // aceita tipo GRUPOS (usado no front) e o formato legado PONTOS_CORRIDOS + FASE_GRUPOS
        boolean faseDeGrupos = fase.getTipoTorneio() == TipoTorneio.GRUPOS
                || (fase.getTipoTorneio() == TipoTorneio.PONTOS_CORRIDOS
                && fase.getAlgoritmoLiga() == AlgoritmoGeracaoLiga.FASE_GRUPOS);
        if (!faseDeGrupos) {
            throw new IllegalArgumentException("Esta fase não é uma fase de grupos.");
        }
        return fase;
    }

    private Partida buscarPartidaDeGrupo(String faseId, String partidaId) {
        Partida partida = partidaRepository.findById(partidaId)
                .orElseThrow(() -> new IllegalArgumentException("Partida não encontrada"));

        if (partida.getFase() == null || !faseId.equals(partida.getFase().getId())
                || partida.getTipoPartida() != TipoPartida.FASE_DE_GRUPOS) {
            throw new IllegalArgumentException("Esta partida não pertence à fase de grupos informada.");
        }
        return partida;
    }

    private Integer zeroSeNulo(Integer v) {
        return v == null ? 0 : v;
    }

    private String nomeGrupo(int indice) {
        return String.valueOf((char) ('A' + indice));
    }
}
