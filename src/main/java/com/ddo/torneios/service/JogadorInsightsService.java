package com.ddo.torneios.service;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.repository.JogadorRepository;
import com.ddo.torneios.repository.PartidaRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JogadorInsightsService {

    private static final int MINIMO_JOGOS_RENDIMENTO = 3;
    private static final int TOP = 3;
    private static final int SALDO_GOLEADA = 3;

    @Autowired
    private JogadorRepository jogadorRepository;

    @Autowired
    private PartidaRepository partidaRepository;

    @Transactional(readOnly = true)
    public InsightsJogadorDTO obterInsights(String jogadorId) {
        if (!jogadorRepository.existsById(jogadorId)) {
            throw new EntityNotFoundException("Jogador não encontrado: " + jogadorId);
        }

        List<ResultadoPartidaProjecaoDTO> resultados = partidaRepository.buscarResultadosCronologicos(jogadorId);

        if (resultados.isEmpty()) {
            return InsightsJogadorDTO.vazio(MINIMO_JOGOS_RENDIMENTO);
        }

        // ---------- Passada única: sequências + candidatos a recorde ----------
        int vitCur = 0, vitMax = 0;
        int invCur = 0, invMax = 0;
        int jejCur = 0, jejMax = 0;

        ResultadoPartidaProjecaoDTO maiorVitoria = null;
        ResultadoPartidaProjecaoDTO maiorDerrota = null;
        ResultadoPartidaProjecaoDTO maisGols = null;

        for (ResultadoPartidaProjecaoDTO r : resultados) {
            int pro = r.golsPro();
            int contra = r.golsContra();
            boolean venceu = pro > contra;
            boolean perdeu = pro < contra;

            vitCur = venceu ? vitCur + 1 : 0;
            invCur = perdeu ? 0 : invCur + 1;
            jejCur = venceu ? 0 : jejCur + 1;

            vitMax = Math.max(vitMax, vitCur);
            invMax = Math.max(invMax, invCur);
            jejMax = Math.max(jejMax, jejCur);

            // Empates nos critérios mantêm o recorde mais antigo (quem chegou primeiro)
            if (venceu && (maiorVitoria == null || superaVitoria(r, maiorVitoria))) {
                maiorVitoria = r;
            }
            if (perdeu && (maiorDerrota == null || superaDerrota(r, maiorDerrota))) {
                maiorDerrota = r;
            }
            if (maisGols == null || (pro + contra) > (maisGols.golsPro() + maisGols.golsContra())) {
                maisGols = r;
            }
        }

        SequenciasJogadorDTO sequencias = new SequenciasJogadorDTO(
                criarSequencia(vitMax, vitCur),
                criarSequencia(invMax, invCur),
                criarSequencia(jejMax, jejCur)
        );

        // ---------- Clubes ----------
        ClubesJogadorDTO clubes = montarClubes(jogadorId);

        // ---------- Recordes (1 query com no máximo 3 ids) ----------
        Set<String> ids = new LinkedHashSet<>();
        if (maiorVitoria != null) ids.add(maiorVitoria.partidaId());
        if (maiorDerrota != null) ids.add(maiorDerrota.partidaId());
        ids.add(maisGols.partidaId());

        Map<String, PartidaDetalheProjecaoDTO> detalhes = partidaRepository.buscarDetalhesPartidas(ids).stream()
                .collect(Collectors.toMap(PartidaDetalheProjecaoDTO::partidaId, Function.identity(), (a, b) -> a));

        RecordesJogadorDTO recordes = new RecordesJogadorDTO(
                paraRecorde(maiorVitoria, detalhes, jogadorId),
                paraRecorde(maiorDerrota, detalhes, jogadorId),
                paraRecorde(maisGols, detalhes, jogadorId)
        );

        return new InsightsJogadorDTO(true, resultados.size(), sequencias, clubes, recordes);
    }

    // ----------------------------------------------------------------

    private boolean superaVitoria(ResultadoPartidaProjecaoDTO candidata, ResultadoPartidaProjecaoDTO atual) {
        int saldoC = candidata.golsPro() - candidata.golsContra();
        int saldoA = atual.golsPro() - atual.golsContra();
        return saldoC > saldoA || (saldoC == saldoA && candidata.golsPro() > atual.golsPro());
    }

    private boolean superaDerrota(ResultadoPartidaProjecaoDTO candidata, ResultadoPartidaProjecaoDTO atual) {
        int saldoC = candidata.golsContra() - candidata.golsPro();
        int saldoA = atual.golsContra() - atual.golsPro();
        return saldoC > saldoA || (saldoC == saldoA && candidata.golsContra() > atual.golsContra());
    }

    private SequenciaDTO criarSequencia(int recorde, int atual) {
        return new SequenciaDTO(recorde, atual, atual > 0 && atual == recorde);
    }

    private ClubesJogadorDTO montarClubes(String jogadorId) {
        List<ClubeDesempenhoDTO> todos = partidaRepository.buscarDesempenhoPorClube(jogadorId).stream()
                .map(this::paraClubeDesempenho)
                .toList();

        List<ClubeDesempenhoDTO> maisUsados = todos.stream()
                .sorted(Comparator.comparingInt(ClubeDesempenhoDTO::jogos).reversed()
                        .thenComparing(Comparator.comparingDouble(ClubeDesempenhoDTO::aproveitamento).reversed())
                        .thenComparing(ClubeDesempenhoDTO::nome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(TOP)
                .toList();

        // Rendimento só faz sentido com amostra mínima, senão 1 jogo e 1 vitória daria 100%
        List<ClubeDesempenhoDTO> melhores = todos.stream()
                .filter(c -> c.jogos() >= MINIMO_JOGOS_RENDIMENTO)
                .sorted(Comparator.comparingDouble(ClubeDesempenhoDTO::aproveitamento).reversed()
                        .thenComparing(Comparator.comparingInt(ClubeDesempenhoDTO::jogos).reversed())
                        .thenComparing(Comparator.comparingInt(ClubeDesempenhoDTO::saldoGols).reversed())
                        .thenComparing(ClubeDesempenhoDTO::nome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(TOP)
                .toList();

        return new ClubesJogadorDTO(todos.size(), MINIMO_JOGOS_RENDIMENTO, maisUsados, melhores);
    }

    private ClubeDesempenhoDTO paraClubeDesempenho(ClubeDesempenhoProjecaoDTO p) {
        int jogos = n(p.jogos());
        int v = n(p.vitorias());
        int e = n(p.empates());
        int d = n(p.derrotas());
        int gp = n(p.golsPro());
        int gc = n(p.golsContra());

        // Mesma fórmula do seu findMelhorAproveitamento: (3V + E) / (3J)
        double aproveitamento = jogos > 0
                ? Math.round(((3.0 * v + e) / (3.0 * jogos)) * 1000.0) / 10.0
                : 0.0;

        return new ClubeDesempenhoDTO(p.clubeId(), p.nome(), p.imagem(), jogos, v, e, d, gp, gc, gp - gc, aproveitamento);
    }

    private PartidaRecordeDTO paraRecorde(ResultadoPartidaProjecaoDTO r,
                                          Map<String, PartidaDetalheProjecaoDTO> detalhes,
                                          String jogadorId) {
        if (r == null) return null;

        PartidaDetalheProjecaoDTO d = detalhes.get(r.partidaId());
        if (d == null) return null;

        int diferenca = Math.abs(r.golsPro() - r.golsContra());

        return new PartidaRecordeDTO(
                d.partidaId(), d.dataHora(), d.torneioNome(),
                jogadorId.equals(d.jogadorMandanteId()),
                d.nomeMandante(), d.clubeMandante(), d.imagemClubeMandante(), d.golsMandante(),
                d.nomeVisitante(), d.clubeVisitante(), d.imagemClubeVisitante(), d.golsVisitante(),
                diferenca, diferenca >= SALDO_GOLEADA
        );
    }

    private int n(Long valor) {
        return valor == null ? 0 : valor.intValue();
    }

    /** Todos os clubes usados pelo jogador, já com aproveitamento calculado. */
    public List<ClubeDesempenhoDTO> desempenhoPorClube(String jogadorId) {
        return partidaRepository.buscarDesempenhoPorClube(jogadorId).stream()
                .map(this::paraClubeDesempenho)
                .toList();
    }

    /** Top-3 mais usados e top-3 melhor rendimento (mínimo de jogos) a partir da lista completa. */
    public ClubesJogadorDTO resumirClubes(List<ClubeDesempenhoDTO> todos) {
        List<ClubeDesempenhoDTO> maisUsados = todos.stream()
                .sorted(Comparator.comparingInt(ClubeDesempenhoDTO::jogos).reversed()
                        .thenComparing(Comparator.comparingDouble(ClubeDesempenhoDTO::aproveitamento).reversed())
                        .thenComparing(ClubeDesempenhoDTO::nome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(TOP)
                .toList();

        List<ClubeDesempenhoDTO> melhores = todos.stream()
                .filter(c -> c.jogos() >= MINIMO_JOGOS_RENDIMENTO)
                .sorted(Comparator.comparingDouble(ClubeDesempenhoDTO::aproveitamento).reversed()
                        .thenComparing(Comparator.comparingInt(ClubeDesempenhoDTO::jogos).reversed())
                        .thenComparing(Comparator.comparingInt(ClubeDesempenhoDTO::saldoGols).reversed())
                        .thenComparing(ClubeDesempenhoDTO::nome, Comparator.nullsLast(String::compareToIgnoreCase)))
                .limit(TOP)
                .toList();

        return new ClubesJogadorDTO(todos.size(), MINIMO_JOGOS_RENDIMENTO, maisUsados, melhores);
    }
}