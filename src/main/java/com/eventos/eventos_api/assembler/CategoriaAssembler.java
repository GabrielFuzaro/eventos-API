package com.eventos.eventos_api.assembler;

import java.util.List;
import java.util.stream.Collectors;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

import com.eventos.eventos_api.domain.model.Categoria;
import com.eventos.eventos_api.model.output.CategoriaOutput;

import lombok.AllArgsConstructor;

@AllArgsConstructor
@Component
public class CategoriaAssembler {

    private ModelMapper modelMapper;

    public CategoriaOutput toOutput(Categoria categoria) {
        return modelMapper.map(categoria, CategoriaOutput.class);
    }

    public List<CategoriaOutput> toCollectionOutput(List<Categoria> categorias) {
        return categorias.stream()
            .map(this::toOutput)
            .collect(Collectors.toList());
    }
}
