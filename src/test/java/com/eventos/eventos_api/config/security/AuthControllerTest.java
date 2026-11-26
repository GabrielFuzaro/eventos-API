package com.eventos.eventos_api.config.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.eventos.eventos_api.assembler.UsuarioAssembler;
import com.eventos.eventos_api.domain.exception.NegocioException;
import com.eventos.eventos_api.domain.model.Usuario;
import com.eventos.eventos_api.domain.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private UsuarioAssembler usuarioAssembler;

    @Mock
    private LoginTentativaService loginTentativaService;

    @InjectMocks
    private AuthController authController;

    @Test
    void deveAlterarSenhaComSucessoQuandoDadosForemValidos() {
        Usuario usuario = criarUsuario("maria.souza", "$hashAtual");
        Authentication auth = new UsernamePasswordAuthenticationToken("maria.souza", null);
        AlterarSenhaRequest request = new AlterarSenhaRequest();
        request.setSenhaAtual("senhaAtual123");
        request.setNovaSenha("novaSenha456");

        when(usuarioRepository.findByUsername("maria.souza")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("senhaAtual123", "$hashAtual")).thenReturn(true);
        when(passwordEncoder.matches("novaSenha456", "$hashAtual")).thenReturn(false);
        when(passwordEncoder.encode("novaSenha456")).thenReturn("$hashNova");

        ResponseEntity<Void> resposta = authController.alterarSenha(request, auth);

        assertEquals(HttpStatus.NO_CONTENT, resposta.getStatusCode());
        assertEquals("$hashNova", usuario.getSenha());
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void deveRecusarAlteracaoQuandoSenhaAtualEstiverIncorreta() {
        Usuario usuario = criarUsuario("maria.souza", "$hashAtual");
        Authentication auth = new UsernamePasswordAuthenticationToken("maria.souza", null);
        AlterarSenhaRequest request = new AlterarSenhaRequest();
        request.setSenhaAtual("errada123");
        request.setNovaSenha("novaSenha456");

        when(usuarioRepository.findByUsername("maria.souza")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("errada123", "$hashAtual")).thenReturn(false);

        NegocioException ex = assertThrows(
            NegocioException.class,
            () -> authController.alterarSenha(request, auth)
        );
        assertEquals("A senha atual informada está incorreta.", ex.getMessage());
        verify(usuarioRepository, never()).save(usuario);
    }

    @Test
    void deveRecusarAlteracaoQuandoNovaSenhaForIgualAtual() {
        Usuario usuario = criarUsuario("maria.souza", "$hashAtual");
        Authentication auth = new UsernamePasswordAuthenticationToken("maria.souza", null);
        AlterarSenhaRequest request = new AlterarSenhaRequest();
        request.setSenhaAtual("mesmaSenha123");
        request.setNovaSenha("mesmaSenha123");

        when(usuarioRepository.findByUsername("maria.souza")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("mesmaSenha123", "$hashAtual")).thenReturn(true);

        NegocioException ex = assertThrows(
            NegocioException.class,
            () -> authController.alterarSenha(request, auth)
        );
        assertEquals("A nova senha deve ser diferente da senha atual.", ex.getMessage());
        verify(usuarioRepository, never()).save(usuario);
    }

    private Usuario criarUsuario(String username, String senhaHash) {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setUsername(username);
        usuario.setSenha(senhaHash);
        usuario.setRole("USER");
        return usuario;
    }
}
