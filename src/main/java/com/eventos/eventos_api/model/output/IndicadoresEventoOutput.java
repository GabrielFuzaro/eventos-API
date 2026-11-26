package com.eventos.eventos_api.model.output;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class IndicadoresEventoOutput {

    private long totalEventos;
    private long totalAbertos;
    private long totalLotados;
    private long totalEncerrados;
    private long totalVagas;
}
