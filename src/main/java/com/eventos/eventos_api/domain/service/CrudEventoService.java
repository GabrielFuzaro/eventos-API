package com.eventos.eventos_api.domain.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.transaction.Transactional;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.eventos.eventos_api.assembler.EventoAssembler;
import com.eventos.eventos_api.domain.exception.EntidadeNaoEncontradaException;
import com.eventos.eventos_api.domain.exception.NegocioException;
import com.eventos.eventos_api.domain.model.Categoria;
import com.eventos.eventos_api.domain.model.Evento;
import com.eventos.eventos_api.domain.model.StatusEvento;
import com.eventos.eventos_api.domain.repository.CategoriaRepository;
import com.eventos.eventos_api.domain.repository.EventoRepository;
import com.eventos.eventos_api.domain.repository.ParticipanteRepository;
import com.eventos.eventos_api.model.input.EventoInput;
import com.eventos.eventos_api.model.output.IndicadoresEventoOutput;

import lombok.AllArgsConstructor;

@AllArgsConstructor
@Service
public class CrudEventoService {

    private static final DateTimeFormatter FORMATO_DATA_HORA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final ZoneId FUSO_BRASILIA = ZoneId.of("America/Sao_Paulo");

    private EventoAssembler eventoAssembler;
    private EventoRepository eventoRepository;
    private CategoriaService categoriaService;
    private CategoriaRepository categoriaRepository;
    private ParticipanteRepository participanteRepository;
    private ListaEsperaService listaEsperaService;

    public List<Evento> buscarTodosEventos() {
        return eventoRepository.findAll();
    }

    public Page<Evento> buscarEventosStatus(StatusEvento status, Pageable pageable) {
        if (!eventoRepository.existsByStatus(status)) {
            throw new EntidadeNaoEncontradaException("esse status não existe!");
        }

        return eventoRepository.findByStatus(status, pageable);
    }

    public Evento buscarUnicoEvento(Long eventoId) {
        return eventoRepository.findById(eventoId)
            .orElseThrow(() -> new EntidadeNaoEncontradaException("Esse evento não existe!"));
    }

    public Page<Evento> listarEventosPaginacao(Pageable pageable) {
        return eventoRepository.findAll(pageable);
    }

    public Page<Evento> buscarComFiltros(
        String nome,
        StatusEvento status,
        OffsetDateTime dataInicial,
        OffsetDateTime dataFinal,
        Pageable pageable
    ) {
        return buscarComFiltros(nome, status, null, dataInicial, dataFinal, pageable);
    }

    public Page<Evento> buscarComFiltros(
        String nome,
        StatusEvento status,
        Long categoriaId,
        OffsetDateTime dataInicial,
        OffsetDateTime dataFinal,
        Pageable pageable
    ) {
        validarPeriodo(dataInicial, dataFinal);
        String nomeFiltro = normalizarNome(nome);
        return eventoRepository.buscarComFiltros(nomeFiltro, status, categoriaId, dataInicial, dataFinal, pageable);
    }

    public IndicadoresEventoOutput calcularIndicadores(
        Long categoriaId,
        OffsetDateTime dataInicial,
        OffsetDateTime dataFinal
    ) {
        validarPeriodo(dataInicial, dataFinal);
        List<Evento> eventos = eventoRepository.listarComFiltros(null, null, categoriaId, dataInicial, dataFinal);

        long abertos = 0;
        long lotados = 0;
        long encerrados = 0;
        long vagas = 0;

        for (Evento evento : eventos) {
            vagas += Math.max(evento.getCapacidade_maxima(), 0);
            if (StatusEvento.ABERTO.equals(evento.getStatus())) {
                abertos++;
            } else if (StatusEvento.LOTADO.equals(evento.getStatus())) {
                lotados++;
            } else if (StatusEvento.ENCERRADO.equals(evento.getStatus())) {
                encerrados++;
            }
        }

        return new IndicadoresEventoOutput(eventos.size(), abertos, lotados, encerrados, vagas);
    }

    public byte[] gerarExcelEventos(
        String nome,
        StatusEvento status,
        Long categoriaId,
        OffsetDateTime dataInicial,
        OffsetDateTime dataFinal,
        List<String> colunasOcultas
    ) {
        validarPeriodo(dataInicial, dataFinal);
        List<Evento> eventos = eventoRepository.listarComFiltros(
            normalizarNome(nome),
            status,
            categoriaId,
            dataInicial,
            dataFinal
        );

        if (eventos == null || eventos.isEmpty()) {
            throw new NegocioException("Nenhum evento encontrado para exportar com os filtros selecionados.");
        }

        Set<String> ocultas = new HashSet<String>();
        if (colunasOcultas != null) {
            for (String coluna : colunasOcultas) {
                if (coluna != null) {
                    ocultas.add(coluna.trim().toLowerCase());
                }
            }
        }

        boolean exibirCategoria = !ocultas.contains("categoria");
        boolean exibirVagas = !ocultas.contains("vagas");
        boolean exibirStatus = !ocultas.contains("status");

        List<String> colunas = new ArrayList<String>();
        colunas.add("Data");
        colunas.add("Evento");
        colunas.add("Local");
        if (exibirCategoria) {
            colunas.add("Categoria");
        }
        if (exibirVagas) {
            colunas.add("Vagas");
        }
        if (exibirStatus) {
            colunas.add("Status");
        }

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream saida = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Eventos");
            XSSFColor navyCodiub = new XSSFColor(new java.awt.Color(4, 45, 98), null);

            Font fonteTitulo = workbook.createFont();
            fonteTitulo.setBold(true);
            fonteTitulo.setFontHeightInPoints((short) 15);
            fonteTitulo.setColor(IndexedColors.WHITE.getIndex());

            CellStyle estiloTitulo = workbook.createCellStyle();
            estiloTitulo.setFont(fonteTitulo);
            estiloTitulo.setFillForegroundColor(navyCodiub);
            estiloTitulo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            estiloTitulo.setVerticalAlignment(VerticalAlignment.CENTER);
            estiloTitulo.setAlignment(HorizontalAlignment.CENTER);

            Row linhaTitulo = sheet.createRow(0);
            linhaTitulo.setHeightInPoints(26);
            for (int col = 0; col < colunas.size(); col++) {
                linhaTitulo.createCell(col).setCellStyle(estiloTitulo);
            }
            linhaTitulo.getCell(0).setCellValue("Relatório de Eventos");
            if (colunas.size() > 1) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colunas.size() - 1));
            }

            Font fonteCabecalho = workbook.createFont();
            fonteCabecalho.setBold(true);
            fonteCabecalho.setColor(IndexedColors.WHITE.getIndex());

            CellStyle estiloCabecalho = workbook.createCellStyle();
            estiloCabecalho.cloneStyleFrom(estiloTitulo);
            estiloCabecalho.setFont(fonteCabecalho);

            Row linhaCabecalho = sheet.createRow(1);
            for (int col = 0; col < colunas.size(); col++) {
                Cell cabecalho = linhaCabecalho.createCell(col);
                cabecalho.setCellValue(colunas.get(col).toUpperCase());
                cabecalho.setCellStyle(estiloCabecalho);
            }

            CellStyle estiloTexto = workbook.createCellStyle();
            estiloTexto.setBorderBottom(BorderStyle.THIN);
            estiloTexto.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            estiloTexto.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle estiloCentro = workbook.createCellStyle();
            estiloCentro.cloneStyleFrom(estiloTexto);
            estiloCentro.setAlignment(HorizontalAlignment.CENTER);

            int linha = 2;
            for (Evento evento : eventos) {
                Row row = sheet.createRow(linha++);
                int col = 0;

                Cell celulaData = row.createCell(col++);
                celulaData.setCellValue(formatarDataBrasilia(evento.getData_evento()));
                celulaData.setCellStyle(estiloCentro);

                Cell celulaNome = row.createCell(col++);
                celulaNome.setCellValue(evento.getNome() != null ? evento.getNome() : "");
                celulaNome.setCellStyle(estiloTexto);

                Cell celulaLocal = row.createCell(col++);
                celulaLocal.setCellValue(evento.getLocal() != null ? evento.getLocal() : "");
                celulaLocal.setCellStyle(estiloTexto);

                if (exibirCategoria) {
                    Cell celulaCategoria = row.createCell(col++);
                    String nomeCategoria = evento.getCategoria() != null ? evento.getCategoria().getNome() : "Sem categoria";
                    celulaCategoria.setCellValue(nomeCategoria);
                    celulaCategoria.setCellStyle(estiloCentro);
                }
                if (exibirVagas) {
                    Cell celulaVagas = row.createCell(col++);
                    celulaVagas.setCellValue(evento.getCapacidade_maxima());
                    celulaVagas.setCellStyle(estiloCentro);
                }
                if (exibirStatus) {
                    Cell celulaStatus = row.createCell(col++);
                    celulaStatus.setCellValue(rotuloStatus(evento.getStatus()));
                    celulaStatus.setCellStyle(estiloCentro);
                }
            }

            for (int col = 0; col < colunas.size(); col++) {
                sheet.autoSizeColumn(col);
                sheet.setColumnWidth(col, Math.min(sheet.getColumnWidth(col) + 1000, 255 * 256));
            }

            workbook.write(saida);
            return saida.toByteArray();

        } catch (IOException e) {
            throw new IllegalStateException("Erro ao gerar relatório de eventos em Excel", e);
        }
    }

    @Transactional
    public Evento cadastrar(EventoInput input) {
        Evento evento = new Evento();
        Categoria categoria = categoriaService.buscarUnicaCategoria(input.getCategoriaId());

        evento.setNome(input.getNome());
        evento.setData_evento(input.getData_evento());
        evento.setCapacidade_maxima(input.getCapacidade_maxima());
        evento.setLocal(input.getLocal());
        evento.setStatus(StatusEvento.ABERTO);
        evento.setData(OffsetDateTime.now());
        evento.setCategoria(categoria);

        if (evento.getData_evento().isBefore(OffsetDateTime.now())) {
            throw new NegocioException("Não é permitido cadastrar eventos no passado!");
        }

        return eventoRepository.save(evento);
    }

    @Transactional
    public Evento atualizar(Long eventoId, EventoInput input) {
        Evento evento = eventoRepository.findById(eventoId)
            .orElseThrow(() -> new EntidadeNaoEncontradaException("Evento não encontrado"));

        Categoria categoria = categoriaService.buscarUnicaCategoria(input.getCategoriaId());

        evento.setNome(input.getNome());
        evento.setLocal(input.getLocal());
        evento.setCapacidade_maxima(input.getCapacidade_maxima());
        evento.setData_evento(input.getData_evento());
        evento.setCategoria(categoria);

        if (evento.getData_evento().isBefore(OffsetDateTime.now())) {
            throw new NegocioException("Não é permitido salvar um evento com data no passado!");
        }

        evento.setStatus(StatusEvento.ABERTO);
        Evento eventoSalvo = eventoRepository.save(evento);

        // Se a capacidade aumentou, preenche novas vagas pela fila de espera e recalcula o status
        listaEsperaService.preencherVagas(eventoSalvo);

        return eventoSalvo;
    }

    @Transactional
    public void excluir(Long eventoId) {
        if (!eventoRepository.existsById(eventoId)) {
            throw new EntidadeNaoEncontradaException("Evento não encontrado!");
        }

        long totalParticipantes = participanteRepository.countByEventoId(eventoId);

        if (totalParticipantes > 0) {
            throw new NegocioException("Não é possível excluir um evento que já possui participantes inscritos.");
        }

        listaEsperaService.limparDoEvento(eventoId);
        eventoRepository.deleteById(eventoId);
    }

    @Transactional
    public List<Evento> buscarPeriodo(OffsetDateTime dataInicial, OffsetDateTime dataFinal) {
        validarPeriodo(dataInicial, dataFinal);
        return eventoRepository.buscarEventosPeriodo(dataInicial, dataFinal);
    }

    @Transactional
    public int contarStatus(StatusEvento status) {
        return eventoRepository.contarPorStatus(status);
    }

    private void validarPeriodo(OffsetDateTime dataInicial, OffsetDateTime dataFinal) {
        if (dataInicial != null && dataFinal != null && dataInicial.isAfter(dataFinal)) {
            throw new NegocioException("A data inicial não pode ser depois da data final!");
        }
    }

    private String normalizarNome(String nome) {
        return (nome == null || nome.trim().isEmpty()) ? null : nome.trim();
    }

    private String formatarDataBrasilia(OffsetDateTime data) {
        if (data == null) {
            return "";
        }
        return data.atZoneSameInstant(FUSO_BRASILIA).format(FORMATO_DATA_HORA_BR);
    }

    private String rotuloStatus(StatusEvento status) {
        if (status == null) {
            return "";
        }
        switch (status) {
            case ABERTO:
                return "Aberto";
            case LOTADO:
                return "Lotado";
            case ENCERRADO:
                return "Encerrado";
            default:
                return status.name();
        }
    }
}
