package com.eventos.eventos_api.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.eventos.eventos_api.assembler.EventoAssembler;
import com.eventos.eventos_api.domain.exception.NegocioException;
import com.eventos.eventos_api.domain.model.Categoria;
import com.eventos.eventos_api.domain.model.Evento;
import com.eventos.eventos_api.domain.model.StatusEvento;
import com.eventos.eventos_api.domain.repository.CategoriaRepository;
import com.eventos.eventos_api.domain.repository.EventoRepository;
import com.eventos.eventos_api.domain.repository.ParticipanteRepository;
import com.eventos.eventos_api.model.output.IndicadoresEventoOutput;

@ExtendWith(MockitoExtension.class)
class CrudEventoServiceTest {

    @Mock
    private EventoAssembler eventoAssembler;

    @Mock
    private EventoRepository eventoRepository;

    @Mock
    private CategoriaService categoriaService;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private ParticipanteRepository participanteRepository;

    @Mock
    private ListaEsperaService listaEsperaService;

    @InjectMocks
    private CrudEventoService crudEventoService;

    @Test
    void deveCalcularIndicadoresComSomaDeVagasEStatusCorretos() {
        OffsetDateTime inicio = OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, ZoneOffset.ofHours(-3));
        OffsetDateTime fim = OffsetDateTime.of(2026, 11, 30, 23, 59, 59, 0, ZoneOffset.ofHours(-3));

        Evento aberto = criarEvento(1L, "Palestra TI", StatusEvento.ABERTO, 100);
        Evento lotado = criarEvento(2L, "Workshop Java", StatusEvento.LOTADO, 50);
        Evento encerrado = criarEvento(3L, "Feira Cultural", StatusEvento.ENCERRADO, 200);

        when(eventoRepository.listarComFiltros(null, null, 2L, inicio, fim))
            .thenReturn(Arrays.asList(aberto, lotado, encerrado));

        IndicadoresEventoOutput resultado = crudEventoService.calcularIndicadores(2L, inicio, fim);

        assertEquals(3L, resultado.getTotalEventos());
        assertEquals(1L, resultado.getTotalAbertos());
        assertEquals(1L, resultado.getTotalLotados());
        assertEquals(1L, resultado.getTotalEncerrados());
        assertEquals(350L, resultado.getTotalVagas());
    }

    @Test
    void deveLancarNegocioExceptionQuandoDataInicialForPosteriorDataFinal() {
        OffsetDateTime inicio = OffsetDateTime.of(2026, 12, 10, 0, 0, 0, 0, ZoneOffset.ofHours(-3));
        OffsetDateTime fim = OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(-3));

        NegocioException ex = assertThrows(
            NegocioException.class,
            () -> crudEventoService.calcularIndicadores(null, inicio, fim)
        );
        assertTrue(ex.getMessage().contains("data inicial"));
    }

    @Test
    void deveGerarExcelRespeitandoColunasOcultas() throws Exception {
        Evento evento = criarEvento(10L, "Fórum Municipal", StatusEvento.ABERTO, 80);

        when(eventoRepository.listarComFiltros("Fórum", StatusEvento.ABERTO, 1L, null, null))
            .thenReturn(Collections.singletonList(evento));

        byte[] arquivo = crudEventoService.gerarExcelEventos(
            "  Fórum  ",
            StatusEvento.ABERTO,
            1L,
            null,
            null,
            Arrays.asList("vagas", "STATUS")
        );

        assertNotNull(arquivo);
        assertTrue(arquivo.length > 0);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
            Sheet sheet = wb.getSheet("Eventos");
            assertNotNull(sheet);

            Row cabecalho = sheet.getRow(1);
            assertEquals("DATA", cabecalho.getCell(0).getStringCellValue());
            assertEquals("EVENTO", cabecalho.getCell(1).getStringCellValue());
            assertEquals("LOCAL", cabecalho.getCell(2).getStringCellValue());
            assertEquals("CATEGORIA", cabecalho.getCell(3).getStringCellValue());
            assertEquals(4, cabecalho.getLastCellNum());

            Row linhaDados = sheet.getRow(2);
            assertEquals("Fórum Municipal", linhaDados.getCell(1).getStringCellValue());
            assertEquals("Centro Administrativo", linhaDados.getCell(2).getStringCellValue());
            assertEquals("Palestra", linhaDados.getCell(3).getStringCellValue());
        }
    }

    @Test
    void deveLancarNegocioExceptionAoExportarExcelSemEventos() {
        when(eventoRepository.listarComFiltros(null, null, null, null, null))
            .thenReturn(Collections.emptyList());

        assertThrows(
            NegocioException.class,
            () -> crudEventoService.gerarExcelEventos(null, null, null, null, null, null)
        );
    }

    @Test
    void deveRepassarCategoriaIdENomeNormalizadoAoBuscarComFiltros() {
        Pageable pageable = PageRequest.of(0, 10);
        Evento evento = criarEvento(5L, "Seminário de Inovação", StatusEvento.ABERTO, 120);
        Page<Evento> paginaEsperada = new PageImpl<Evento>(Collections.singletonList(evento), pageable, 1);

        when(eventoRepository.buscarComFiltros(eq("Seminário"), eq(StatusEvento.ABERTO), eq(3L), eq(null), eq(null), eq(pageable)))
            .thenReturn(paginaEsperada);

        Page<Evento> resultado = crudEventoService.buscarComFiltros(
            "  Seminário  ", StatusEvento.ABERTO, 3L, null, null, pageable
        );

        assertFalse(resultado.isEmpty());
        assertEquals(1, resultado.getTotalElements());
        verify(eventoRepository).buscarComFiltros("Seminário", StatusEvento.ABERTO, 3L, null, null, pageable);
    }

    private Evento criarEvento(Long id, String nome, StatusEvento status, int vagas) {
        Categoria categoria = new Categoria();
        categoria.setId(1L);
        categoria.setNome("Palestra");

        Evento evento = new Evento();
        evento.setId(id);
        evento.setNome(nome);
        evento.setLocal("Centro Administrativo");
        evento.setStatus(status);
        evento.setCapacidade_maxima(vagas);
        evento.setCategoria(categoria);
        evento.setData_evento(OffsetDateTime.of(2026, 11, 20, 14, 0, 0, 0, ZoneOffset.ofHours(-3)));
        return evento;
    }
}
