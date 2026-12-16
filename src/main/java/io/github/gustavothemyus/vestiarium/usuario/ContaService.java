package io.github.gustavothemyus.vestiarium.usuario;

import io.github.gustavothemyus.vestiarium.foto.FotoStorage;
import io.github.gustavothemyus.vestiarium.peca.PecaService;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.usuario.ContaDtos.ContaResposta;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dados da propria conta: nome, senha e foto de perfil. Tudo parte do usuario autenticado (RNF-06). */
@Service
public class ContaService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final FotoStorage fotos;

    public ContaService(UsuarioRepository usuarios, PasswordEncoder encoder, FotoStorage fotos) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.fotos = fotos;
    }

    @Transactional(readOnly = true)
    public ContaResposta ver(Long usuarioId) {
        return ContaResposta.de(buscar(usuarioId));
    }

    @Transactional
    public ContaResposta renomear(Long usuarioId, String nome) {
        Usuario u = buscar(usuarioId);
        u.renomear(nome.trim());
        return ContaResposta.de(u);
    }

    @Transactional
    public void trocarSenha(Long usuarioId, String senhaAtual, String novaSenha) {
        Usuario u = buscar(usuarioId);
        if (u.isSenhaDefinida() && (senhaAtual == null || !encoder.matches(senhaAtual, u.getSenhaHash()))) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "SENHA_ATUAL_INCORRETA",
                    "A senha atual não confere", "senhaAtual");
        }
        u.trocarSenha(encoder.encode(novaSenha));
    }

    /** A tela ja manda o recorte quadrado final (JPEG), entao o limite e o mesmo das pecas. */
    @Transactional
    public ContaResposta definirFoto(Long usuarioId, byte[] bytes) {
        Usuario u = buscar(usuarioId);
        if (bytes == null || bytes.length == 0) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "FOTO_INVALIDA", "Envie a foto", "arquivo");
        }
        if (bytes.length > PecaService.FOTO_MAX_BYTES) {
            throw new NegocioException(HttpStatus.PAYLOAD_TOO_LARGE, "FOTO_GRANDE", "A foto passa de 1 MB", "arquivo");
        }
        String tipo = PecaService.tipoDaImagem(bytes);
        if (tipo == null) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "FOTO_INVALIDA",
                    "Use uma imagem JPEG, PNG ou WebP", "arquivo");
        }
        String anterior = u.getFotoUrl();
        u.definirFoto(fotos.enviar(usuarioId, bytes, tipo));
        fotos.remover(anterior);
        return ContaResposta.de(u);
    }

    @Transactional
    public ContaResposta removerFoto(Long usuarioId) {
        Usuario u = buscar(usuarioId);
        String anterior = u.getFotoUrl();
        u.definirFoto(null);
        fotos.remover(anterior);
        return ContaResposta.de(u);
    }

    private Usuario buscar(Long usuarioId) {
        return usuarios.findById(usuarioId).orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                "CONTA_NAO_ENCONTRADA", "Conta não encontrada", null));
    }
}
