package com.ddo.torneios.repository;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.model.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PartidaRepository extends JpaRepository<Partida, String> {
    List<Partida> findByFaseIdOrderByDataHoraAsc(String faseId);

    @Query("SELECT p FROM Partida p " +
            "WHERE p.fase.id = :faseId " +
            "AND (p.mandante.id = :jogadorClubeId OR p.visitante.id = :jogadorClubeId) " +
            "ORDER BY p.dataHora ASC")
    List<Partida> findByJogadorNaFase(@Param("faseId") String faseId,
                                      @Param("jogadorClubeId") String jogadorClubeId);

    @Query("SELECT p FROM Partida p " +
            "WHERE LOWER(p.mandante.jogador.nome) LIKE LOWER(CONCAT('%', :termo, '%')) " +
            "OR LOWER(p.visitante.jogador.nome) LIKE LOWER(CONCAT('%', :termo, '%')) " +
            "OR LOWER(p.mandante.clube.nome) LIKE LOWER(CONCAT('%', :termo, '%')) " +
            "OR LOWER(p.visitante.clube.nome) LIKE LOWER(CONCAT('%', :termo, '%'))")
    List<Partida> buscarAutocomplete(@Param("termo") String termo, Pageable pageable);

    List<Partida> findByFaseId(String faseId);
    List<Partida> findByRodadaId(String rodadaId);

    boolean existsByFaseAndRealizadaTrue(FaseTorneio fase);

    @Modifying
    @Query("DELETE FROM Partida p WHERE p.fase = :fase AND p.rodada IS NULL")
    void deleteByFaseAndRodadaIsNull(@Param("fase") FaseTorneio fase);

    List<Partida> findByFaseAndRealizadaTrue(FaseTorneio fase);

    @Query("SELECT COUNT(p) > 0 FROM Partida p " +
            "WHERE p.fase = :fase " +
            "AND p.etapaMataMata = :etapa " +
            "AND p.chaveIndex = :chave " +
            "AND p.realizada = false")
    boolean existeJogoPendente(@Param("fase") FaseTorneio fase,
                               @Param("etapa") FaseMataMata etapa,
                               @Param("chave") Integer chave);

    List<Partida> findByFaseAndEtapaMataMataAndChaveIndex(FaseTorneio fase, FaseMataMata etapa, Integer chave);

    List<Partida> findByFase(FaseTorneio fase);

    @Query(value = """
    SELECT new com.ddo.torneios.dto.PartidaHistoricoDTO(
        p.id,
        f.id,
        r.id,
        r.numero,
        p.dataHora,
        p.estadio,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante,
        p.golsVisitante,
        p.realizada,
        p.wo,
        CASE WHEN p.penaltis.golsMandante IS NOT NULL AND p.penaltis.golsVisitante IS NOT NULL
             THEN true ELSE false END,
        p.penaltis.golsMandante,
        p.penaltis.golsVisitante,
        p.anulada,
        p.motivoAnulacao
    )
    FROM Partida p
    JOIN p.fase f
    LEFT JOIN p.rodada r
    JOIN p.mandante m JOIN m.jogador mj JOIN m.clube mc
    JOIN p.visitante v JOIN v.jogador vj JOIN v.clube vc
    WHERE (mj.id = :jogadorId OR vj.id = :jogadorId)
    AND p.realizada = :realizada
    AND p.anulada = false
    """,
                countQuery = """
    SELECT count(p)
    FROM Partida p
    JOIN p.mandante m JOIN m.jogador mj
    JOIN p.visitante v JOIN v.jogador vj
    WHERE (mj.id = :jogadorId OR vj.id = :jogadorId)
    AND p.realizada = :realizada
    AND p.anulada = false
    """)
    Page<PartidaHistoricoDTO> findPorJogadorIdEStatus(
            @Param("jogadorId") String jogadorId,
            @Param("realizada") boolean realizada,
            Pageable pageable
    );

    @Query(value = """
    SELECT new com.ddo.torneios.dto.PartidaHistoricoDTO(
        p.id,
        f.id,
        r.id,
        r.numero,
        p.dataHora,
        p.estadio,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante,
        p.golsVisitante,
        p.realizada,
        p.wo,
        CASE WHEN p.penaltis.golsMandante IS NOT NULL AND p.penaltis.golsVisitante IS NOT NULL
             THEN true ELSE false END,
        p.penaltis.golsMandante,
        p.penaltis.golsVisitante,
        p.anulada,
        p.motivoAnulacao
    )
    FROM Partida p
    JOIN p.fase f
    LEFT JOIN p.rodada r
    JOIN p.mandante m JOIN m.jogador mj JOIN m.clube mc
    JOIN p.visitante v JOIN v.jogador vj JOIN v.clube vc
    WHERE (mj.id = :jogadorId OR vj.id = :jogadorId)
    AND p.anulada = true
    """,
                countQuery = """
    SELECT count(p)
    FROM Partida p
    JOIN p.mandante m JOIN m.jogador mj
    JOIN p.visitante v JOIN v.jogador vj
    WHERE (mj.id = :jogadorId OR vj.id = :jogadorId)
    AND p.anulada = true
    """)
    Page<PartidaHistoricoDTO> findAnuladasPorJogadorId(
            @Param("jogadorId") String jogadorId,
            Pageable pageable
    );

    @Query("SELECT p FROM Partida p " +
            "WHERE p.fase.id = :faseId " +
            "AND (p.mandante.jogador.id = :jogadorId OR p.visitante.jogador.id = :jogadorId) " +
            "ORDER BY p.dataHora DESC")
    List<Partida> findPorFaseEJogador(@Param("faseId") String faseId,
                                      @Param("jogadorId") String jogadorId);

    int countByFaseId(String id);

    boolean existsByFaseId(String faseId);

    @Query("SELECT p FROM Partida p WHERE p.fase.id = :faseId ORDER BY p.chaveIndex ASC")
    List<Partida> findPartidasMataMataOrdenadas(@Param("faseId") String faseId);

    @Query("SELECT p FROM Partida p " +
            "JOIN FETCH p.mandante m JOIN FETCH m.jogador jm " +
            "JOIN FETCH p.visitante v JOIN FETCH v.jogador jv " +
            "WHERE p.realizada = true " +
            "AND (jm.id = :jogadorId OR jv.id = :jogadorId)")
    List<Partida> findHistoricoCompletoPorJogador(@Param("jogadorId") String jogadorId);

    @Query(value = """
        SELECT
            t.adversarioId,
            t.adversarioNome,
            t.adversarioDiscord,
            t.adversarioImagem,
            SUM(t.jogos) as totalJogos,
            SUM(t.vitoria) as minhasVitorias,
            SUM(t.empate) as meusEmpates,
            SUM(t.golsFeitos) as meusGols,
            SUM(t.golsSofridos) as golsSofridos
        FROM (
            SELECT
                jv.id as adversarioId,
                jv.nome as adversarioNome,
                jv.discord as adversarioDiscord,
                jv.imagem as adversarioImagem,
                1 as jogos,
                CASE 
                    WHEN p.gols_mandante > p.gols_visitante THEN 1
                    WHEN p.gols_mandante = p.gols_visitante AND COALESCE(p.penaltis_mandante, 0) > COALESCE(p.penaltis_visitante, 0) THEN 1
                    ELSE 0 
                END as vitoria,
                CASE 
                    WHEN p.gols_mandante = p.gols_visitante AND p.penaltis_mandante IS NULL THEN 1
                    ELSE 0 
                END as empate,
                p.gols_mandante as golsFeitos,
                p.gols_visitante as golsSofridos
            FROM partida p
            INNER JOIN jogador_clube m ON p.mandante_id = m.id
            INNER JOIN jogador jm ON m.jogador_id = jm.id
            INNER JOIN jogador_clube v ON p.visitante_id = v.id
            INNER JOIN jogador jv ON v.jogador_id = jv.id
            WHERE jm.id = :jogadorId AND p.realizada = true

            UNION ALL

            SELECT
                jm.id as adversarioId,
                jm.nome as adversarioNome,
                jm.discord as adversarioDiscord,
                jm.imagem as adversarioImagem,
                1 as jogos,
                CASE 
                    WHEN p.gols_visitante > p.gols_mandante THEN 1
                    WHEN p.gols_visitante = p.gols_mandante AND COALESCE(p.penaltis_visitante, 0) > COALESCE(p.penaltis_mandante, 0) THEN 1
                    ELSE 0 
                END as vitoria,
                CASE 
                    WHEN p.gols_visitante = p.gols_mandante AND p.penaltis_mandante IS NULL THEN 1
                    ELSE 0 
                END as empate,
                p.gols_visitante as golsFeitos,
                p.gols_mandante as golsSofridos
            FROM partida p
            INNER JOIN jogador_clube m ON p.mandante_id = m.id
            INNER JOIN jogador jm ON m.jogador_id = jm.id
            INNER JOIN jogador_clube v ON p.visitante_id = v.id
            INNER JOIN jogador jv ON v.jogador_id = jv.id
            WHERE jv.id = :jogadorId AND p.realizada = true
        ) as t
        GROUP BY t.adversarioId, t.adversarioNome, t.adversarioDiscord, t.adversarioImagem
        ORDER BY SUM(t.vitoria) DESC, (SUM(t.golsFeitos) - SUM(t.golsSofridos)) DESC
        LIMIT 3
    """, nativeQuery = true)
    List<PatoProjection> findTop3Patos(@Param("jogadorId") String jogadorId);

    @Query(value = """
        SELECT t.resultado 
        FROM (
            SELECT 
                p.data_hora,
                CASE 
                    WHEN (jm.id = :jogadorId AND (p.gols_mandante > p.gols_visitante OR (p.gols_mandante = p.gols_visitante AND COALESCE(p.penaltis_mandante, 0) > COALESCE(p.penaltis_visitante, 0)))) THEN 'V'
                    WHEN (jv.id = :jogadorId AND (p.gols_visitante > p.gols_mandante OR (p.gols_visitante = p.gols_mandante AND COALESCE(p.penaltis_visitante, 0) > COALESCE(p.penaltis_mandante, 0)))) THEN 'V'
                    WHEN (p.gols_mandante = p.gols_visitante AND p.penaltis_mandante IS NULL) THEN 'E'
                    ELSE 'D'
                END as resultado
            FROM partida p
            INNER JOIN jogador_clube m ON p.mandante_id = m.id
            INNER JOIN jogador jm ON m.jogador_id = jm.id
            INNER JOIN jogador_clube v ON p.visitante_id = v.id
            INNER JOIN jogador jv ON v.jogador_id = jv.id
            WHERE (jm.id = :jogadorId OR jv.id = :jogadorId)
              AND p.realizada = true
            ORDER BY p.data_hora DESC
            LIMIT 5
        ) as t
        ORDER BY t.data_hora ASC
    """, nativeQuery = true)
    List<String> buscarUltimos5Resultados(@Param("jogadorId") String jogadorId);

    @Query("SELECT p FROM Partida p WHERE (p.mandante.id = :jcId OR p.visitante.id = :jcId) AND p.realizada = false")
    List<Partida> findPartidasNaoRealizadasPorJogadorClube(@Param("jcId") String jogadorClubeId);

    @Query("SELECT p FROM Partida p " +
            "WHERE p.fase.torneio.id = :torneioId " +
            "AND (p.mandante.jogador.id = :jogadorId OR p.visitante.jogador.id = :jogadorId)")
    List<Partida> findByJogadorAndTorneio(@Param("jogadorId") String jogadorId,
                                          @Param("torneioId") String torneioId,
                                          Sort sort);

    @Query("SELECT p FROM Partida p " +
            "WHERE p.fase.id = :faseId " +
            "AND (p.mandante.jogador.id = :jogadorId OR p.visitante.jogador.id = :jogadorId)")
    List<Partida> findByJogadorAndFase(@Param("jogadorId") String jogadorId,
                                       @Param("faseId") String faseId,
                                       Sort sort);

    @Query("SELECT p FROM Partida p WHERE p.fase.id = :faseId " +
            "AND p.chaveIndex = :chaveIndex " +
            "AND p.tipoPartida = :tipoIda")
    Optional<Partida> findPartidaIda(
            @Param("faseId") String faseId,
            @Param("chaveIndex") Integer chaveIndex,
            @Param("tipoIda") TipoPartida tipoIda
    );

    @Query(value = """
        SELECT 
            COUNT(*) as totalJogos,
            SUM(CASE 
                WHEN (m.jogador_id = :idMandanteAtual AND (p.gols_mandante > p.gols_visitante OR (p.gols_mandante = p.gols_visitante AND p.penaltis_mandante > p.penaltis_visitante))) THEN 1
                WHEN (v.jogador_id = :idMandanteAtual AND (p.gols_visitante > p.gols_mandante OR (p.gols_visitante = p.gols_mandante AND p.penaltis_visitante > p.penaltis_mandante))) THEN 1
                ELSE 0 
            END) as vitoriasMandanteAtual,
            
            SUM(CASE 
                WHEN (p.gols_mandante = p.gols_visitante AND p.penaltis_mandante IS NULL) THEN 1 
                ELSE 0 
            END) as empates,
            
            SUM(CASE 
                WHEN (m.jogador_id = :idVisitanteAtual AND (p.gols_mandante > p.gols_visitante OR (p.gols_mandante = p.gols_visitante AND p.penaltis_mandante > p.penaltis_visitante))) THEN 1
                WHEN (v.jogador_id = :idVisitanteAtual AND (p.gols_visitante > p.gols_mandante OR (p.gols_visitante = p.gols_mandante AND p.penaltis_visitante > p.penaltis_mandante))) THEN 1
                ELSE 0 
            END) as vitoriasVisitanteAtual
            
        FROM partida p
        JOIN jogador_clube m ON p.mandante_id = m.id
        JOIN jogador_clube v ON p.visitante_id = v.id
        WHERE p.realizada = true
        AND (
            (m.jogador_id = :idMandanteAtual AND v.jogador_id = :idVisitanteAtual) 
            OR 
            (m.jogador_id = :idVisitanteAtual AND v.jogador_id = :idMandanteAtual)
        )
    """, nativeQuery = true)
    HistoricoConfrontoProjection findResumoConfrontoDireto(
            @Param("idMandanteAtual") String idMandanteAtual,
            @Param("idVisitanteAtual") String idVisitanteAtual
    );

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaDetalheProjection(
        p.id, f.id, r.id, r.numero,
        p.etapaMataMata, p.chaveIndex,
        p.dataHora, p.estadio, p.linkPartida,
        new com.ddo.torneios.dto.JogadorClubeDTO(
            m.id, mj.id, mj.nome, mj.imagem,
            mc.id, mc.nome, mc.imagem, mc.sigla,
            mt.id, mt.nome,
            m.totalGolsMarcados, m.totalGolsSofridos, m.partidasJogadas,
            m.pontosCoeficiente, m.statusTemporada,
            m.vitorias, m.empates, m.derrotas,
            m.totalCartoesAmarelos, m.totalCartoesVermelhos, m.balancoFinanceiro
        ),
        new com.ddo.torneios.dto.JogadorClubeDTO(
            v.id, vj.id, vj.nome, vj.imagem,
            vc.id, vc.nome, vc.imagem, vc.sigla,
            vt.id, vt.nome,
            v.totalGolsMarcados, v.totalGolsSofridos, v.partidasJogadas,
            v.pontosCoeficiente, v.statusTemporada,
            v.vitorias, v.empates, v.derrotas,
            v.totalCartoesAmarelos, v.totalCartoesVermelhos, v.balancoFinanceiro
        ),
        p.golsMandante, p.golsVisitante,
        p.realizada, p.wo, p.houveProrrogacao,
        p.penaltis.golsMandante, p.penaltis.golsVisitante,
        p.logEventos,
        p.cartoesAmarelosMandante, p.cartoesVermelhosMandante,
        p.cartoesAmarelosVisitante, p.cartoesVermelhosVisitante,
        p.coeficienteMandante, p.coeficienteVisitante,
        p.tipoPartida,
        pp.id, p.slotNaProxima,
        p.receitaMandante, p.receitaVisitante,
        p.anulada, p.motivoAnulacao, p.anuladaEm
    )
    FROM Partida p
    JOIN p.fase f
    LEFT JOIN p.rodada r
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj LEFT JOIN m.clube mc LEFT JOIN m.temporada mt
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj LEFT JOIN v.clube vc LEFT JOIN v.temporada vt
    LEFT JOIN p.proximaPartida pp
    WHERE p.id = :id
    """)
    Optional<PartidaDetalheProjection> buscarDetalhePorId(@Param("id") String id);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaClassificacaoProjection(
        p.mandante.id, p.visitante.id, p.golsMandante, p.golsVisitante,
        p.cartoesAmarelosMandante, p.cartoesVermelhosMandante,
        p.cartoesAmarelosVisitante, p.cartoesVermelhosVisitante
    )
    FROM Partida p
    WHERE p.fase = :fase AND p.realizada = true
    """)
    List<PartidaClassificacaoProjection> buscarDadosClassificacao(@Param("fase") FaseTorneio fase);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaBracketProjection(
        p.id, p.etapaMataMata, p.chaveIndex, p.tipoPartida, p.realizada,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante, p.golsVisitante,
        p.penaltis.golsMandante, p.penaltis.golsVisitante
    )
    FROM Partida p
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj LEFT JOIN m.clube mc
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj LEFT JOIN v.clube vc
    WHERE p.fase = :fase AND p.etapaMataMata IS NOT NULL
    """)
    List<PartidaBracketProjection> buscarBracketPorFase(@Param("fase") FaseTorneio fase);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaConfrontoDTO(
        p.id, p.tipoPartida, p.realizada, p.dataHora, p.estadio,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante, p.golsVisitante,
        p.penaltis.golsMandante, p.penaltis.golsVisitante,
        CASE WHEN p.penaltis.golsMandante IS NOT NULL AND p.penaltis.golsVisitante IS NOT NULL
             THEN true ELSE false END
    )
    FROM Partida p
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj LEFT JOIN m.clube mc
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj LEFT JOIN v.clube vc
    WHERE p.fase = :fase AND p.etapaMataMata = :etapa AND p.chaveIndex = :chaveIndex
    ORDER BY p.tipoPartida ASC
    """)
    List<PartidaConfrontoDTO> buscarDetalhesConfronto(@Param("fase") FaseTorneio fase,
                                                      @Param("etapa") FaseMataMata etapa,
                                                      @Param("chaveIndex") Integer chaveIndex);

    @Query(value = """
    SELECT
        t.adversarioId,
        t.adversarioNome,
        t.adversarioDiscord,
        t.adversarioImagem,
        SUM(t.jogos) as totalJogos,
        SUM(t.vitoria) as minhasVitorias,
        SUM(t.empate) as meusEmpates,
        SUM(t.golsFeitos) as meusGols,
        SUM(t.golsSofridos) as golsSofridos
    FROM (
        SELECT
            jv.id as adversarioId,
            jv.nome as adversarioNome,
            jv.discord as adversarioDiscord,
            jv.imagem as adversarioImagem,
            1 as jogos,
            CASE 
                WHEN p.gols_mandante > p.gols_visitante THEN 1
                WHEN p.gols_mandante = p.gols_visitante AND COALESCE(p.penaltis_mandante, 0) > COALESCE(p.penaltis_visitante, 0) THEN 1
                ELSE 0 
            END as vitoria,
            CASE 
                WHEN p.gols_mandante = p.gols_visitante AND p.penaltis_mandante IS NULL THEN 1
                ELSE 0 
            END as empate,
            p.gols_mandante as golsFeitos,
            p.gols_visitante as golsSofridos
        FROM partida p
        INNER JOIN jogador_clube m ON p.mandante_id = m.id
        INNER JOIN jogador jm ON m.jogador_id = jm.id
        INNER JOIN jogador_clube v ON p.visitante_id = v.id
        INNER JOIN jogador jv ON v.jogador_id = jv.id
        WHERE jm.id = :jogadorId AND p.realizada = true

        UNION ALL

        SELECT
            jm.id as adversarioId,
            jm.nome as adversarioNome,
            jm.discord as adversarioDiscord,
            jm.imagem as adversarioImagem,
            1 as jogos,
            CASE 
                WHEN p.gols_visitante > p.gols_mandante THEN 1
                WHEN p.gols_visitante = p.gols_mandante AND COALESCE(p.penaltis_visitante, 0) > COALESCE(p.penaltis_mandante, 0) THEN 1
                ELSE 0 
            END as vitoria,
            CASE 
                WHEN p.gols_visitante = p.gols_mandante AND p.penaltis_mandante IS NULL THEN 1
                ELSE 0 
            END as empate,
            p.gols_visitante as golsFeitos,
            p.gols_mandante as golsSofridos
        FROM partida p
        INNER JOIN jogador_clube m ON p.mandante_id = m.id
        INNER JOIN jogador jm ON m.jogador_id = jm.id
        INNER JOIN jogador_clube v ON p.visitante_id = v.id
        INNER JOIN jogador jv ON v.jogador_id = jv.id
        WHERE jv.id = :jogadorId AND p.realizada = true
    ) as t
    GROUP BY t.adversarioId, t.adversarioNome, t.adversarioDiscord, t.adversarioImagem
    ORDER BY (SUM(t.jogos) - SUM(t.vitoria) - SUM(t.empate)) DESC,
             (SUM(t.golsSofridos) - SUM(t.golsFeitos)) DESC
    LIMIT 3
""", nativeQuery = true)
    List<PatoProjection> findTop3Carrascos(@Param("jogadorId") String jogadorId);

    @Query("""
    SELECT new com.ddo.torneios.dto.RecordePartidaDTO(
        p.id,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante, p.golsVisitante, p.dataHora, p.estadio
    )
    FROM Partida p
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj LEFT JOIN m.clube mc
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj LEFT JOIN v.clube vc
    WHERE p.realizada = true
    AND (p.golsMandante + p.golsVisitante) = (
        SELECT MAX(p2.golsMandante + p2.golsVisitante) FROM Partida p2 WHERE p2.realizada = true
    )
""")
    List<RecordePartidaDTO> findPartidaComMaisGols();

    @Query("""
    SELECT new com.ddo.torneios.dto.RecordePartidaDTO(
        p.id,
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        new com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante, p.golsVisitante, p.dataHora, p.estadio
    )
    FROM Partida p
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj LEFT JOIN m.clube mc
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj LEFT JOIN v.clube vc
    WHERE p.realizada = true
    AND ABS(p.golsMandante - p.golsVisitante) = (
        SELECT MAX(ABS(p2.golsMandante - p2.golsVisitante)) FROM Partida p2 WHERE p2.realizada = true
    )
""")
    List<RecordePartidaDTO> findMaiorGoleada();

    @Query("SELECT p FROM Partida p " +
            "WHERE p.fase.torneio.id = :torneioId " +
            "AND (p.mandante.id = :jcId OR p.visitante.id = :jcId) " +
            "AND p.realizada = false")
    List<Partida> findPartidasNaoRealizadasPorJogadorClubeETorneio(@Param("jcId") String jogadorClubeId,
                                                                   @Param("torneioId") String torneioId);

    @Query("SELECT COUNT(p) > 0 FROM Partida p WHERE (p.mandante.id = :jcId OR p.visitante.id = :jcId) AND p.realizada = true")
    boolean existsPartidaRealizadaPorJogadorClube(@Param("jcId") String jogadorClubeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Partida p SET p.mandante.id = :sobreviventeId WHERE p.mandante.id = :antigoId")
    void reatribuirMandante(String antigoId, String sobreviventeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Partida p SET p.visitante.id = :sobreviventeId WHERE p.visitante.id = :antigoId")
    void reatribuirVisitante(String antigoId, String sobreviventeId);

    @Query("""
        SELECT new com.ddo.torneios.dto.PartidaResultadoDTO(
            p.id, p.mandante.jogador.id, p.visitante.jogador.id,
            p.golsMandante, p.golsVisitante,
            p.penaltis.golsMandante, p.penaltis.golsVisitante,
            p.wo, p.dataHora
        )
        FROM Partida p
        WHERE p.realizada = true
        AND (p.mandante.jogador.id = :jogadorId OR p.visitante.jogador.id = :jogadorId)
        ORDER BY p.dataHora ASC
    """)
    List<PartidaResultadoDTO> buscarResultadosDoJogador(@Param("jogadorId") String jogadorId);

    @Modifying
    @Query("UPDATE Partida p SET p.rankSnapshotMandante = :snapshot WHERE p.id = :id")
    void atualizarSnapshotMandante(@Param("id") String id, @Param("snapshot") String snapshot);

    @Modifying
    @Query("UPDATE Partida p SET p.rankSnapshotVisitante = :snapshot WHERE p.id = :id")
    void atualizarSnapshotVisitante(@Param("id") String id, @Param("snapshot") String snapshot);

    @Query("SELECT p.rankSnapshotMandante FROM Partida p WHERE p.id = :id")
    String buscarSnapshotMandante(@Param("id") String id);

    @Query("SELECT p.rankSnapshotVisitante FROM Partida p WHERE p.id = :id")
    String buscarSnapshotVisitante(@Param("id") String id);

    @Modifying
    @Query("UPDATE Partida p SET p.rankSnapshotMandante = NULL, p.rankSnapshotVisitante = NULL")
    void limparTodosSnapshots();

    @Modifying
    @Query("UPDATE Partida p SET p.rankSnapshotMandante = NULL WHERE p.mandante.jogador.id = :jogadorId")
    void limparSnapshotsMandanteDoJogador(@Param("jogadorId") String jogadorId);

    @Modifying
    @Query("UPDATE Partida p SET p.rankSnapshotVisitante = NULL WHERE p.visitante.jogador.id = :jogadorId")
    void limparSnapshotsVisitanteDoJogador(@Param("jogadorId") String jogadorId);

    @Query("""
    SELECT new com.ddo.torneios.dto.PlacarIdaDTO(p.golsMandante, p.golsVisitante, p.realizada)
    FROM Partida p
    WHERE p.fase.id = :faseId
      AND p.chaveIndex = :chaveIndex
      AND p.tipoPartida = :tipoIda
      AND p.mandante.id = :visitanteVoltaId
      AND p.visitante.id = :mandanteVoltaId
    ORDER BY p.dataHora DESC
    """)
    List<PlacarIdaDTO> buscarPlacarIda(
            @Param("faseId") String faseId,
            @Param("chaveIndex") Integer chaveIndex,
            @Param("tipoIda") TipoPartida tipoIda,
            @Param("visitanteVoltaId") String visitanteVoltaId,
            @Param("mandanteVoltaId") String mandanteVoltaId);

    @Query(value = """
    SELECT j.id AS jogadorId, j.nome AS nomeJogador, COUNT(*) AS totalDerrotasWo
    FROM (
        SELECT jc.jogador_id AS jogador_id
        FROM partida p
        JOIN jogador_clube jc ON jc.id = p.mandante_id
        WHERE p.wo = true AND p.realizada = true
          AND p.gols_mandante IS NOT NULL AND p.gols_visitante IS NOT NULL
          AND p.gols_mandante < p.gols_visitante
        UNION ALL
        SELECT jc.jogador_id AS jogador_id
        FROM partida p
        JOIN jogador_clube jc ON jc.id = p.visitante_id
        WHERE p.wo = true AND p.realizada = true
          AND p.gols_mandante IS NOT NULL AND p.gols_visitante IS NOT NULL
          AND p.gols_visitante < p.gols_mandante
    ) derrotas
    JOIN jogador j ON j.id = derrotas.jogador_id
    GROUP BY j.id, j.nome
    ORDER BY totalDerrotasWo DESC
    LIMIT :limite
    """, nativeQuery = true)
    List<TopJogadorWoProjection> buscarTopJogadoresDerrotasWo(@Param("limite") int limite);

    @Query("""
    SELECT NEW com.ddo.torneios.dto.PartidaHistoricoDTO(
        p.id,
        p.fase.id,
        r.id,
        r.numero,
        p.dataHora,
        p.estadio,
        NEW com.ddo.torneios.dto.JogadorClubeResumoDTO(
            m.id, mj.id, mj.nome, mj.imagem, mc.id, mc.nome, mc.imagem, mc.sigla
        ),
        NEW com.ddo.torneios.dto.JogadorClubeResumoDTO(
            v.id, vj.id, vj.nome, vj.imagem, vc.id, vc.nome, vc.imagem, vc.sigla
        ),
        p.golsMandante,
        p.golsVisitante,
        p.realizada,
        p.wo,
        CASE WHEN p.penaltis.golsMandante IS NOT NULL AND p.penaltis.golsVisitante IS NOT NULL THEN true ELSE false END,
        p.penaltis.golsMandante,
        p.penaltis.golsVisitante,
        p.anulada,
        p.motivoAnulacao
    )
    FROM Partida p
    JOIN p.mandante m JOIN m.jogador mj JOIN m.clube mc
    JOIN p.visitante v JOIN v.jogador vj JOIN v.clube vc
    LEFT JOIN p.rodada r
    WHERE p.realizada = true
    AND ((mj.id = :id1 AND vj.id = :id2) OR (mj.id = :id2 AND vj.id = :id1))
    ORDER BY p.dataHora DESC
    """)
    List<PartidaHistoricoDTO> buscarConfrontosDiretos(@Param("id1") String id1, @Param("id2") String id2);

    @Query("""
    select p.id as id,
           p.golsMandante as golsMandante,
           p.golsVisitante as golsVisitante,
           cm.estrelas as estrelasMandante,
           cv.estrelas as estrelasVisitante,
           comp.valor as valorCompeticao
    from Partida p
    join p.mandante jcm join jcm.clube cm
    join p.visitante jcv join jcv.clube cv
    join p.fase f join f.torneio t join t.competicao comp
    where p.id = :id
    """)
    Optional<PartidaCoeficienteProjection> buscarDadosParaCoeficiente(@Param("id") String id);

    @Query("""
    select p from Partida p
    join fetch p.mandante m join fetch m.jogador jm join fetch m.clube
    join fetch p.visitante v join fetch v.jogador jv join fetch v.clube
    join fetch p.fase f join fetch f.torneio t join fetch t.competicao
    where p.id = :id
    """)
    Optional<Partida> buscarPartidaCompleta(@Param("id") String id);

    @Query("""
    SELECT new com.ddo.torneios.dto.AgregadoCasaForaDTO(
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube <> 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube <> 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube <> 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube = 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube = 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId AND cm.ligaClube = 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube = 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube = 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId AND cv.ligaClube = 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),

        SUM(CASE WHEN m.jogador.id = :jogadorId THEN p.golsMandante ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :jogadorId THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :jogadorId THEN p.golsMandante ELSE 0L END)
    )
    FROM Partida p
    JOIN p.mandante m
    JOIN m.clube cm
    JOIN p.visitante v
    JOIN v.clube cv
    WHERE (m.jogador.id = :jogadorId OR v.jogador.id = :jogadorId)
      AND p.anulada = false
      AND p.golsMandante IS NOT NULL
      AND p.golsVisitante IS NOT NULL
    """)
    AgregadoCasaForaDTO buscarAgregadoCasaFora(@Param("jogadorId") String jogadorId);

    @Query("""
    SELECT new com.ddo.torneios.dto.AgregadoCasaForaParDTO(
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube = 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube = 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 AND cm.ligaClube = 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),

        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube <> 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube = 'SELECAO' AND p.golsMandante > p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube = 'SELECAO' AND p.golsMandante = p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 AND cm.ligaClube = 'SELECAO' AND p.golsMandante < p.golsVisitante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube <> 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante > p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante = p.golsMandante THEN 1L ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 AND cv.ligaClube = 'SELECAO' AND p.golsVisitante < p.golsMandante THEN 1L ELSE 0L END),

        SUM(CASE WHEN m.jogador.id = :id1 THEN p.golsMandante ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id1 THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id1 THEN p.golsMandante ELSE 0L END),

        SUM(CASE WHEN m.jogador.id = :id2 THEN p.golsMandante ELSE 0L END),
        SUM(CASE WHEN m.jogador.id = :id2 THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 THEN p.golsVisitante ELSE 0L END),
        SUM(CASE WHEN v.jogador.id = :id2 THEN p.golsMandante ELSE 0L END)
    )
    FROM Partida p
    JOIN p.mandante m
    JOIN m.clube cm
    JOIN p.visitante v
    JOIN v.clube cv
    WHERE (m.jogador.id IN (:id1, :id2) OR v.jogador.id IN (:id1, :id2))
      AND p.anulada = false
      AND p.golsMandante IS NOT NULL
      AND p.golsVisitante IS NOT NULL
    """)
    AgregadoCasaForaParDTO buscarAgregadoCasaForaPar(@Param("id1") String id1, @Param("id2") String id2);

    @Query("""
    SELECT new com.ddo.torneios.dto.AgregadoEstiloParDTO(
        SUM(CASE WHEN jc.jogador.id = :id1 THEN jc.partidasJogadas ELSE 0 END),
        SUM(CASE WHEN jc.jogador.id = :id1 THEN jc.totalGolsMarcados ELSE 0 END),
        SUM(CASE WHEN jc.jogador.id = :id1 THEN jc.totalGolsSofridos ELSE 0 END),
        AVG(CASE WHEN jc.jogador.id = :id1 THEN c.estrelas ELSE NULL END),

        SUM(CASE WHEN jc.jogador.id = :id2 THEN jc.partidasJogadas ELSE 0 END),
        SUM(CASE WHEN jc.jogador.id = :id2 THEN jc.totalGolsMarcados ELSE 0 END),
        SUM(CASE WHEN jc.jogador.id = :id2 THEN jc.totalGolsSofridos ELSE 0 END),
        AVG(CASE WHEN jc.jogador.id = :id2 THEN c.estrelas ELSE NULL END)
    )
    FROM JogadorClube jc
    JOIN jc.clube c
    WHERE jc.jogador.id IN (:id1, :id2)
      AND jc.partidasJogadas > 0
    """)
    AgregadoEstiloParDTO buscarAgregadoEstiloPar(@Param("id1") String id1, @Param("id2") String id2);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaProbabilidadeDTO(
        p.id, p.realizada, p.fase.id, p.chaveIndex, p.tipoPartida, p.etapaMataMata,

        jm.id, jm.nome, jm.partidasJogadas, jm.vitorias, jm.golsMarcados, jm.golsSofridos,
        m.partidasJogadas, m.aproveitamento, m.totalGolsMarcados, m.totalGolsSofridos, cm.estrelas,

        jv.id, jv.nome, jv.partidasJogadas, jv.vitorias, jv.golsMarcados, jv.golsSofridos,
        v.partidasJogadas, v.aproveitamento, v.totalGolsMarcados, v.totalGolsSofridos, cv.estrelas
    )
    FROM Partida p
    LEFT JOIN p.mandante m
    LEFT JOIN m.jogador jm
    LEFT JOIN m.clube cm
    LEFT JOIN p.visitante v
    LEFT JOIN v.jogador jv
    LEFT JOIN v.clube cv
    WHERE p.id = :id
    """)
    Optional<PartidaProbabilidadeDTO> buscarPartidaParaProbabilidade(@Param("id") String id);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaIdaResultadoDTO(p.golsMandante, p.golsVisitante)
    FROM Partida p
    WHERE p.fase.id = :faseId
      AND p.chaveIndex = :chaveIndex
      AND p.tipoPartida = :tipo
      AND p.realizada = true
    """)
    Optional<PartidaIdaResultadoDTO> buscarResultadoPartidaIda(
            @Param("faseId") String faseId,
            @Param("chaveIndex") Integer chaveIndex,
            @Param("tipo") TipoPartida tipo
    );

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaIdaResultadoDTO(p.golsMandante, p.golsVisitante)
    FROM Partida p
    WHERE p.proximaPartida.id = :partidaVoltaId
      AND p.realizada = true
      AND p.anulada = false
    """)
    Optional<PartidaIdaResultadoDTO> buscarResultadoPartidaIdaPorProximaPartida(@Param("partidaVoltaId") String partidaVoltaId);

    @Query("""
    SELECT new com.ddo.torneios.dto.MediasGolsCasaForaDTO(
        AVG(CASE WHEN m.jogador.id = :mandanteId THEN p.golsMandante ELSE NULL END),
        AVG(CASE WHEN m.jogador.id = :mandanteId THEN p.golsVisitante ELSE NULL END),
        AVG(CASE WHEN v.jogador.id = :visitanteId THEN p.golsVisitante ELSE NULL END),
        AVG(CASE WHEN v.jogador.id = :visitanteId THEN p.golsMandante ELSE NULL END)
    )
    FROM Partida p
    JOIN p.mandante m
    JOIN p.visitante v
    WHERE (m.jogador.id = :mandanteId OR v.jogador.id = :visitanteId)
      AND p.anulada = false
      AND p.golsMandante IS NOT NULL
      AND p.golsVisitante IS NOT NULL
    """)
    MediasGolsCasaForaDTO buscarMediasGolsCasaFora(
            @Param("mandanteId") String mandanteId,
            @Param("visitanteId") String visitanteId
    );

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaTrocaProjection(
        p.id, p.fase.id, p.tipoPartida, p.realizada, m.id, v.id, pp.id
    )
    FROM Partida p
    LEFT JOIN p.mandante m
    LEFT JOIN p.visitante v
    LEFT JOIN p.proximaPartida pp
    WHERE p.id = :id
    """)
    Optional<PartidaTrocaProjection> buscarParaTroca(@Param("id") String id);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaTrocaProjection(
        p.id, p.fase.id, p.tipoPartida, p.realizada, m.id, v.id, pp.id
    )
    FROM Partida p
    LEFT JOIN p.mandante m
    LEFT JOIN p.visitante v
    LEFT JOIN p.proximaPartida pp
    WHERE p.proximaPartida.id = :partidaVoltaId
    """)
    Optional<PartidaTrocaProjection> buscarPartidaIdaPorProxima(@Param("partidaVoltaId") String partidaVoltaId);

    @Modifying
    @Query("UPDATE Partida p SET p.mandante = :jogadorClube WHERE p.id = :partidaId")
    int atualizarMandante(@Param("partidaId") String partidaId, @Param("jogadorClube") JogadorClube jogadorClube);

    @Modifying
    @Query("UPDATE Partida p SET p.visitante = :jogadorClube WHERE p.id = :partidaId")
    int atualizarVisitante(@Param("partidaId") String partidaId, @Param("jogadorClube") JogadorClube jogadorClube);

    @Modifying
    @Query("""
    UPDATE Partida p
    SET p.anulada = true, p.motivoAnulacao = :motivo, p.anuladaEm = :agora
    WHERE p.fase.id = :faseId
      AND p.realizada = false
      AND p.anulada = false
    """)
    int anularPorFase(@Param("faseId") String faseId, @Param("motivo") String motivo, @Param("agora") LocalDateTime agora);

    @Modifying
    @Query("""
    UPDATE Partida p
    SET p.anulada = true, p.motivoAnulacao = :motivo, p.anuladaEm = :agora
    WHERE p.fase.torneio.id = :torneioId
      AND p.realizada = false
      AND p.anulada = false
    """)
    int anularPorTorneio(@Param("torneioId") String torneioId, @Param("motivo") String motivo, @Param("agora") LocalDateTime agora);

    @Modifying
    @Query("""
    UPDATE Partida p
    SET p.anulada = true, p.motivoAnulacao = :motivo, p.anuladaEm = :agora
    WHERE p.fase.torneio.temporada.id = :temporadaId
      AND p.realizada = false
      AND p.anulada = false
    """)
    int anularPorTemporada(@Param("temporadaId") String temporadaId, @Param("motivo") String motivo, @Param("agora") LocalDateTime agora);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaHistoricoResumoDTO(
        jm.id, p.golsMandante, p.golsVisitante
    )
    FROM Partida p
    JOIN p.mandante m JOIN m.jogador jm
    JOIN p.visitante v JOIN v.jogador jv
    WHERE p.realizada = true AND p.anulada = false
      AND ((jm.id = :id1 AND jv.id = :id2) OR (jm.id = :id2 AND jv.id = :id1))
    ORDER BY p.dataHora DESC
    """)
    List<PartidaHistoricoResumoDTO> buscarTodosConfrontosDiretos(
            @Param("id1") String id1, @Param("id2") String id2);

    @Query("""
    SELECT new com.ddo.torneios.dto.PartidaIdaResultadoDTO(p.golsMandante, p.golsVisitante)
    FROM Partida p
    JOIN p.mandante m JOIN m.jogador jm
    JOIN p.visitante v JOIN v.jogador jv
    WHERE p.proximaPartida.id = :partidaVoltaId
      AND p.realizada = true
      AND p.anulada = false
      AND p.tipoPartida IN (com.ddo.torneios.model.TipoPartida.MATA_MATA_IDA, com.ddo.torneios.model.TipoPartida.FINAL_IDA)
      AND p.etapaMataMata = :etapaMataMata
      AND ((jm.id = :mandanteVoltaId AND jv.id = :visitanteVoltaId) OR (jm.id = :visitanteVoltaId AND jv.id = :mandanteVoltaId))
    """)
    Optional<PartidaIdaResultadoDTO> buscarResultadoPartidaIdaPorProximaPartida(
            @Param("partidaVoltaId") String partidaVoltaId,
            @Param("mandanteVoltaId") String mandanteVoltaId,
            @Param("visitanteVoltaId") String visitanteVoltaId,
            @Param("etapaMataMata") FaseMataMata etapaMataMata
    );

    @Query("""
SELECT new com.ddo.torneios.dto.PartidaFinalDTO(
    p.id, p.fase.id, p.tipoPartida, p.dataHora, p.realizada, p.wo, p.houveProrrogacao,
    jm.id, jm.nome, jv.id, jv.nome,
    p.golsMandante, p.golsVisitante,
    p.penaltis.golsMandante, p.penaltis.golsVisitante,
    p.linkPartida
)
FROM Partida p
LEFT JOIN p.mandante m LEFT JOIN m.jogador jm
LEFT JOIN p.visitante v LEFT JOIN v.jogador jv
WHERE p.tipoPartida IN :tipos AND p.anulada = false
ORDER BY p.dataHora DESC NULLS LAST
""")
    Page<PartidaFinalDTO> buscarFinais(@Param("tipos") List<TipoPartida> tipos, Pageable pageable);

    @Query("""
SELECT new com.ddo.torneios.dto.PartidaFinalDTO(
    p.id, p.fase.id, p.tipoPartida, p.dataHora, p.realizada, p.wo, p.houveProrrogacao,
    jm.id, jm.nome, jv.id, jv.nome,
    p.golsMandante, p.golsVisitante,
    p.penaltis.golsMandante, p.penaltis.golsVisitante,
    p.linkPartida
)
FROM Partida p
LEFT JOIN p.mandante m LEFT JOIN m.jogador jm
LEFT JOIN p.visitante v LEFT JOIN v.jogador jv
WHERE p.tipoPartida IN :tipos AND p.anulada = false AND p.realizada = true
ORDER BY p.dataHora DESC NULLS LAST
""")
    Page<PartidaFinalDTO> buscarFinaisRealizadas(@Param("tipos") List<TipoPartida> tipos, Pageable pageable);

    @Query("""
SELECT new com.ddo.torneios.dto.PartidaFinalDTO(
    p.id, p.fase.id, p.tipoPartida, p.dataHora, p.realizada, p.wo, p.houveProrrogacao,
    jm.id, jm.nome, jv.id, jv.nome,
    p.golsMandante, p.golsVisitante,
    p.penaltis.golsMandante, p.penaltis.golsVisitante,
    p.linkPartida
)
FROM Partida p
LEFT JOIN p.mandante m LEFT JOIN m.jogador jm
LEFT JOIN p.visitante v LEFT JOIN v.jogador jv
WHERE p.tipoPartida IN :tipos AND p.anulada = false AND p.realizada = false
ORDER BY p.dataHora ASC NULLS LAST
""")
    Page<PartidaFinalDTO> buscarFinaisPendentes(@Param("tipos") List<TipoPartida> tipos, Pageable pageable);

    @Query("""
SELECT new com.ddo.torneios.dto.PartidaFinalDTO(
    p.id, p.fase.id, p.tipoPartida, p.dataHora, p.realizada, p.wo, p.houveProrrogacao,
    jm.id, jm.nome, jv.id, jv.nome,
    p.golsMandante, p.golsVisitante,
    p.penaltis.golsMandante, p.penaltis.golsVisitante,
    p.linkPartida
)
FROM Partida p
LEFT JOIN p.mandante m LEFT JOIN m.jogador jm
LEFT JOIN p.visitante v LEFT JOIN v.jogador jv
WHERE p.tipoPartida IN :tipos AND p.anulada = false
  AND (jm.id = :jogadorId OR jv.id = :jogadorId)
ORDER BY p.dataHora DESC NULLS LAST
""")
    Page<PartidaFinalDTO> buscarFinaisPorJogador(
            @Param("tipos") List<TipoPartida> tipos,
            @Param("jogadorId") String jogadorId,
            Pageable pageable);

    /** Resultados do jogador, na ótica dele, em ordem cronológica. Só partidas com placar e não anuladas. */
    @Query("""
        SELECT new com.ddo.torneios.dto.ResultadoPartidaProjecaoDTO(
            p.id,
            CASE WHEN m.jogador.id = :jogadorId THEN p.golsMandante ELSE p.golsVisitante END,
            CASE WHEN m.jogador.id = :jogadorId THEN p.golsVisitante ELSE p.golsMandante END
        )
        FROM Partida p
        LEFT JOIN p.mandante m
        LEFT JOIN p.visitante v
        WHERE (m.jogador.id = :jogadorId OR v.jogador.id = :jogadorId)
          AND p.golsMandante IS NOT NULL
          AND p.golsVisitante IS NOT NULL
          AND p.anulada = false
        ORDER BY p.dataHora ASC NULLS LAST, p.id ASC
    """)
    List<ResultadoPartidaProjecaoDTO> buscarResultadosCronologicos(@Param("jogadorId") String jogadorId);

    /** Uma linha por clube usado pelo jogador, já agregada no banco. */
    @Query("""
        SELECT new com.ddo.torneios.dto.ClubeDesempenhoProjecaoDTO(
            c.id, c.nome, c.imagem,
            COUNT(p),
            SUM(CASE WHEN (p.mandante.id = jc.id AND p.golsMandante > p.golsVisitante)
                       OR (p.visitante.id = jc.id AND p.golsVisitante > p.golsMandante) THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.golsMandante = p.golsVisitante THEN 1 ELSE 0 END),
            SUM(CASE WHEN (p.mandante.id = jc.id AND p.golsMandante < p.golsVisitante)
                       OR (p.visitante.id = jc.id AND p.golsVisitante < p.golsMandante) THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.mandante.id = jc.id THEN p.golsMandante ELSE p.golsVisitante END),
            SUM(CASE WHEN p.mandante.id = jc.id THEN p.golsVisitante ELSE p.golsMandante END)
        )
        FROM Partida p
        JOIN JogadorClube jc ON (jc.id = p.mandante.id OR jc.id = p.visitante.id)
        JOIN jc.clube c
        WHERE jc.jogador.id = :jogadorId
          AND p.golsMandante IS NOT NULL
          AND p.golsVisitante IS NOT NULL
          AND p.anulada = false
        GROUP BY c.id, c.nome, c.imagem
    """)
    List<ClubeDesempenhoProjecaoDTO> buscarDesempenhoPorClube(@Param("jogadorId") String jogadorId);

    /** Detalhes (nomes, clubes, placar, torneio) apenas das partidas-recorde (no máximo 3). */
    @Query("""
        SELECT new com.ddo.torneios.dto.PartidaDetalheProjecaoDTO(
            p.id, p.dataHora, t.nome,
            mj.id,
            mj.nome, mc.nome, mc.imagem, p.golsMandante,
            vj.nome, vc.nome, vc.imagem, p.golsVisitante
        )
        FROM Partida p
        LEFT JOIN p.fase f
        LEFT JOIN f.torneio t
        LEFT JOIN p.mandante m
        LEFT JOIN m.jogador mj
        LEFT JOIN m.clube mc
        LEFT JOIN p.visitante v
        LEFT JOIN v.jogador vj
        LEFT JOIN v.clube vc
        WHERE p.id IN :ids
    """)
    List<PartidaDetalheProjecaoDTO> buscarDetalhesPartidas(@Param("ids") Collection<String> ids);

    /** Adversários do jogador quando ele joga como mandante (agregado no banco). */
    @Query("""
        SELECT new com.ddo.torneios.dto.OponenteProjecaoDTO(
            vj.id, vj.nome, vj.imagem,
            COUNT(p),
            SUM(CASE WHEN p.golsMandante > p.golsVisitante THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.golsMandante = p.golsVisitante THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.golsMandante < p.golsVisitante THEN 1 ELSE 0 END),
            SUM(p.golsMandante), SUM(p.golsVisitante)
        )
        FROM Partida p
        JOIN p.mandante m JOIN m.jogador mj
        JOIN p.visitante v JOIN v.jogador vj
        WHERE mj.id = :jogadorId
          AND p.golsMandante IS NOT NULL AND p.golsVisitante IS NOT NULL
          AND p.anulada = false
        GROUP BY vj.id, vj.nome, vj.imagem
    """)
    List<OponenteProjecaoDTO> buscarOponentesComoMandante(@Param("jogadorId") String jogadorId);

    /** Adversários do jogador quando ele joga como visitante (agregado no banco). */
    @Query("""
        SELECT new com.ddo.torneios.dto.OponenteProjecaoDTO(
            mj.id, mj.nome, mj.imagem,
            COUNT(p),
            SUM(CASE WHEN p.golsVisitante > p.golsMandante THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.golsVisitante = p.golsMandante THEN 1 ELSE 0 END),
            SUM(CASE WHEN p.golsVisitante < p.golsMandante THEN 1 ELSE 0 END),
            SUM(p.golsVisitante), SUM(p.golsMandante)
        )
        FROM Partida p
        JOIN p.mandante m JOIN m.jogador mj
        JOIN p.visitante v JOIN v.jogador vj
        WHERE vj.id = :jogadorId
          AND p.golsMandante IS NOT NULL AND p.golsVisitante IS NOT NULL
          AND p.anulada = false
        GROUP BY mj.id, mj.nome, mj.imagem
    """)
    List<OponenteProjecaoDTO> buscarOponentesComoVisitante(@Param("jogadorId") String jogadorId);

    @Query("""
    SELECT new com.ddo.torneios.dto.FaseDesempenhoProjecaoDTO(
        f.tipoTorneio,
        COUNT(p),
        SUM(CASE WHEN (mj.id = :jogadorId AND p.golsMandante > p.golsVisitante)
                   OR (vj.id = :jogadorId AND p.golsVisitante > p.golsMandante) THEN 1 ELSE 0 END),
        SUM(CASE WHEN p.golsMandante = p.golsVisitante THEN 1 ELSE 0 END),
        SUM(CASE WHEN (mj.id = :jogadorId AND p.golsMandante < p.golsVisitante)
                   OR (vj.id = :jogadorId AND p.golsVisitante < p.golsMandante) THEN 1 ELSE 0 END),
        SUM(CASE WHEN mj.id = :jogadorId THEN p.golsMandante ELSE p.golsVisitante END),
        SUM(CASE WHEN mj.id = :jogadorId THEN p.golsVisitante ELSE p.golsMandante END),
        SUM(CASE WHEN p.penaltis.golsMandante IS NOT NULL
                  AND p.penaltis.golsVisitante IS NOT NULL THEN 1 ELSE 0 END),
        SUM(CASE WHEN p.penaltis.golsMandante IS NOT NULL
                  AND p.penaltis.golsVisitante IS NOT NULL
                  AND ((mj.id = :jogadorId AND p.penaltis.golsMandante > p.penaltis.golsVisitante)
                    OR (vj.id = :jogadorId AND p.penaltis.golsVisitante > p.penaltis.golsMandante))
             THEN 1 ELSE 0 END)
    )
    FROM Partida p
    JOIN p.fase f
    LEFT JOIN p.mandante m LEFT JOIN m.jogador mj
    LEFT JOIN p.visitante v LEFT JOIN v.jogador vj
    WHERE (mj.id = :jogadorId OR vj.id = :jogadorId)
      AND p.golsMandante IS NOT NULL AND p.golsVisitante IS NOT NULL
      AND p.anulada = false
    GROUP BY f.tipoTorneio
""")
    List<FaseDesempenhoProjecaoDTO> buscarDesempenhoPorTipoFase(@Param("jogadorId") String jogadorId);

    public interface PartidaGrupoProjection {
        String getId();
        String getGrupo();
        Integer getRodada();
        String getMandanteId();
        String getVisitanteId();
        Integer getGolsMandante();
        Integer getGolsVisitante();
        Boolean getRealizada();
        Boolean getWo();
        Boolean getAnulada();
    }

    @Query("SELECT p.id AS id, pf.grupo AS grupo, r.numero AS rodada, " +
            "p.mandante.id AS mandanteId, p.visitante.id AS visitanteId, " +
            "p.golsMandante AS golsMandante, p.golsVisitante AS golsVisitante, " +
            "p.realizada AS realizada, p.wo AS wo, p.anulada AS anulada " +
            "FROM Partida p " +
            "JOIN p.rodada r " +
            "JOIN ParticipacaoFase pf ON pf.fase = p.fase AND pf.jogadorClube = p.mandante " +
            "WHERE p.fase.id = :faseId AND p.tipoPartida = com.ddo.torneios.model.TipoPartida.FASE_DE_GRUPOS " +
            "ORDER BY pf.grupo, r.numero")
    List<PartidaGrupoProjection> buscarPartidasDeGrupos(@Param("faseId") String faseId);

    boolean existsByFaseIdAndRealizadaFalseAndAnuladaFalse(String faseId);

    long countByFaseIdAndRealizadaFalseAndAnuladaFalse(String faseId);
}
