package com.ddo.torneios.controller;

import com.ddo.torneios.dto.ConfigurarGruposRequestDTO;
import com.ddo.torneios.dto.FaseGruposDTO;
import com.ddo.torneios.dto.LinhaClassificacaoGrupoDTO;
import com.ddo.torneios.dto.ResultadoPartidaGrupoRequestDTO;
import com.ddo.torneios.service.FaseGruposService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/fase-torneio/{faseId}/grupos")
@RequiredArgsConstructor
public class FaseGruposController {

    private final FaseGruposService faseGruposService;

    /** Classificação e partidas de todos os grupos. */
    @GetMapping
    public ResponseEntity<FaseGruposDTO> obter(@PathVariable String faseId) {
        return ResponseEntity.ok(faseGruposService.obterFaseGrupos(faseId));
    }

    /** Define os grupos (sorteio ou manual). As partidas são geradas depois por POST /fase-torneio/{id}/gerar. */
    @PostMapping("/configurar")
    public ResponseEntity<FaseGruposDTO> configurar(
            @PathVariable String faseId,
            @RequestBody @Valid ConfigurarGruposRequestDTO request) {
        faseGruposService.configurarGrupos(faseId, request);
        return ResponseEntity.ok(faseGruposService.obterFaseGrupos(faseId));
    }

    /**
     * Ranking geral dos classificados (melhores 1ºs, melhores 2ºs...), para o mata-mata.
     * classificadosPorGrupo <= 0 devolve todos.
     */
    @GetMapping("/ranking-geral")
    public ResponseEntity<List<LinhaClassificacaoGrupoDTO>> rankingGeral(
            @PathVariable String faseId,
            @RequestParam(defaultValue = "2") int classificadosPorGrupo) {
        return ResponseEntity.ok(faseGruposService.rankingGeral(faseId, classificadosPorGrupo));
    }

    @PostMapping("/partidas/{partidaId}/resultado")
    public ResponseEntity<Void> registrarResultado(
            @PathVariable String faseId,
            @PathVariable String partidaId,
            @RequestBody @Valid ResultadoPartidaGrupoRequestDTO request) {
        faseGruposService.registrarResultado(faseId, partidaId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/partidas/{partidaId}/desfazer")
    public ResponseEntity<Void> desfazerResultado(
            @PathVariable String faseId,
            @PathVariable String partidaId) {
        faseGruposService.desfazerResultado(faseId, partidaId);
        return ResponseEntity.ok().build();
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<String> tratarRegraDeNegocio(RuntimeException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
