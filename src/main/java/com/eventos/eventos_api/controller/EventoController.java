package com.eventos.eventos_api.controller;

import java.time.OffsetDateTime;
import java.util.List;

import javax.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.eventos.eventos_api.assembler.EventoAssembler;
import com.eventos.eventos_api.domain.model.Evento;
import com.eventos.eventos_api.domain.model.StatusEvento;
import com.eventos.eventos_api.domain.service.CrudEventoService;
import com.eventos.eventos_api.model.input.EventoInput;
import com.eventos.eventos_api.model.output.EventoOutput;
import com.eventos.eventos_api.model.output.IndicadoresEventoOutput;

import lombok.AllArgsConstructor;

@RestController
@AllArgsConstructor
@RequestMapping("/eventos")
public class EventoController {

    private CrudEventoService crudEventoService;
    private EventoAssembler eventoAssembler;

    @GetMapping("/{eventoId}")
    public EventoOutput listarUnicoEvento(@PathVariable Long eventoId) {
        return eventoAssembler.toOutput(crudEventoService.buscarUnicoEvento(eventoId));
    }

    @GetMapping
    public Page<EventoOutput> listarEventosPaginacao(
        Pageable pageable,
        @RequestParam(required = false) String nome,
        @RequestParam(required = false) StatusEvento status,
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataInicial,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataFinal
    ) {
        return eventoAssembler.toCollectionOutput(
            crudEventoService.buscarComFiltros(nome, status, categoriaId, dataInicial, dataFinal, pageable)
        );
    }

    @GetMapping("/indicadores")
    public IndicadoresEventoOutput indicadores(
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataInicial,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataFinal
    ) {
        return crudEventoService.calcularIndicadores(categoriaId, dataInicial, dataFinal);
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> baixarExcelEventos(
        @RequestParam(required = false) String nome,
        @RequestParam(required = false) StatusEvento status,
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataInicial,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataFinal,
        @RequestParam(required = false) List<String> colunasOcultas
    ) {
        byte[] arquivo = crudEventoService.gerarExcelEventos(
            nome, status, categoriaId, dataInicial, dataFinal, colunasOcultas
        );

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=eventos.xlsx")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(arquivo);
    }

    @GetMapping("/filtro/{statusEvento}")
    public Page<EventoOutput> listarEventosStatus(Pageable pageable, @PathVariable StatusEvento statusEvento) {
        return eventoAssembler.toCollectionOutput(crudEventoService.buscarEventosStatus(statusEvento, pageable));
    }

    @GetMapping("/periodo")
    public List<EventoOutput> buscarPeriodo(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataInicial,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime dataFinal
    ) {
        return eventoAssembler.toCollectionOutput(crudEventoService.buscarPeriodo(dataInicial, dataFinal));
    }

    @GetMapping("status")
    public int contarStatus(@RequestParam StatusEvento status) {
        return crudEventoService.contarStatus(status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventoOutput cadastrarEvento(@Valid @RequestBody EventoInput input) {
        Evento evento = crudEventoService.cadastrar(input);
        return eventoAssembler.toOutput(evento);
    }

    @PutMapping("/{eventoId}")
    public ResponseEntity<EventoOutput> atualizarEvento(
        @PathVariable Long eventoId,
        @Valid @RequestBody EventoInput input
    ) {
        Evento evento = crudEventoService.atualizar(eventoId, input);
        return ResponseEntity.ok(eventoAssembler.toOutput(evento));
    }

    @DeleteMapping("/{eventoId}")
    public ResponseEntity<Void> excluirEvento(@PathVariable Long eventoId) {
        crudEventoService.excluir(eventoId);
        return ResponseEntity.noContent().build();
    }
}
