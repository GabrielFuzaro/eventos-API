package com.eventos.eventos_api.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.eventos.eventos_api.assembler.CategoriaAssembler;
import com.eventos.eventos_api.domain.service.CategoriaService;
import com.eventos.eventos_api.model.output.CategoriaOutput;

import lombok.AllArgsConstructor;

@RestController
@AllArgsConstructor
@RequestMapping("/categorias")
public class CategoriaController {

    private CategoriaService categoriaService;
    private CategoriaAssembler categoriaAssembler;

    @GetMapping
    public List<CategoriaOutput> listarTodas() {
        return categoriaAssembler.toCollectionOutput(categoriaService.listarTodasCatorias());
    }
}
