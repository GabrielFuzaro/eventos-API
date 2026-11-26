package com.eventos.eventos_api.domain.repository;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.eventos.eventos_api.domain.model.Evento;
import com.eventos.eventos_api.domain.model.StatusEvento;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    @Query("SELECT e FROM Evento e " +
        "WHERE e.data_evento < :agora " +
        "AND (e.status = 'ABERTO' OR e.status = 'LOTADO')")
    List<Evento> buscarEventosParaEncerrar(
        @Param("agora") OffsetDateTime agora
    );

    Page<Evento> findByStatus(StatusEvento status, Pageable pageable);

    boolean existsByStatus(StatusEvento status);

    @Query("SELECT e FROM Evento e " +
        "WHERE e.data_evento >= :dataInicial " +
        "AND e.data_evento <= :dataFinal " +
        "ORDER BY e.data_evento")
    List<Evento> buscarEventosPeriodo(
        @Param("dataInicial") OffsetDateTime dataInicial,
        @Param("dataFinal") OffsetDateTime dataFinal
    );

    // Filtros combinados paginados: cada filtro nulo é ignorado
    @Query("SELECT e FROM Evento e " +
        "WHERE (:nome IS NULL OR LOWER(e.nome) LIKE LOWER(CONCAT('%', :nome, '%'))) " +
        "AND (:status IS NULL OR e.status = :status) " +
        "AND (:categoriaId IS NULL OR e.categoria.id = :categoriaId) " +
        "AND (:dataInicial IS NULL OR e.data_evento >= :dataInicial) " +
        "AND (:dataFinal IS NULL OR e.data_evento <= :dataFinal)")
    Page<Evento> buscarComFiltros(
        @Param("nome") String nome,
        @Param("status") StatusEvento status,
        @Param("categoriaId") Long categoriaId,
        @Param("dataInicial") OffsetDateTime dataInicial,
        @Param("dataFinal") OffsetDateTime dataFinal,
        Pageable pageable
    );

    // Mesmos filtros sem paginação para cálculo de indicadores do dashboard e exportação Excel
    @Query("SELECT e FROM Evento e " +
        "WHERE (:nome IS NULL OR LOWER(e.nome) LIKE LOWER(CONCAT('%', :nome, '%'))) " +
        "AND (:status IS NULL OR e.status = :status) " +
        "AND (:categoriaId IS NULL OR e.categoria.id = :categoriaId) " +
        "AND (:dataInicial IS NULL OR e.data_evento >= :dataInicial) " +
        "AND (:dataFinal IS NULL OR e.data_evento <= :dataFinal) " +
        "ORDER BY e.data_evento DESC, e.id DESC")
    List<Evento> listarComFiltros(
        @Param("nome") String nome,
        @Param("status") StatusEvento status,
        @Param("categoriaId") Long categoriaId,
        @Param("dataInicial") OffsetDateTime dataInicial,
        @Param("dataFinal") OffsetDateTime dataFinal
    );

    @Query("SELECT count(e) FROM Evento e WHERE e.status = :status")
    int contarPorStatus(@Param("status") StatusEvento status);
}
