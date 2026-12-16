package io.github.gustavothemyus.vestiarium.ia;

import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/ia/foto")
public class FotoIaController {

    public record Config(boolean ativo) {
    }

    public record ImagemResposta(String imagem, String tipo) {
    }

    private static final int MAX_POR_HORA = 20;
    private static final Set<String> TIPOS = Set.of("image/jpeg", "image/png", "image/webp");

    private final GeminiFoto gemini;
    private final Map<Long, Deque<Instant>> usos = new HashMap<>();

    public FotoIaController(GeminiFoto gemini) {
        this.gemini = gemini;
    }

    /** O front só mostra o botão quando isto devolve ativo = true. */
    @GetMapping("/config")
    public Config config() {
        return new Config(gemini.ativo());
    }

    @PostMapping(value = "/melhorar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImagemResposta melhorar(@AuthenticationPrincipal Long usuarioId, @RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        if (!gemini.ativo()) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "IA_INDISPONIVEL", "A melhoria de foto com IA não está ativa", null);
        }
        String tipo = arquivo.getContentType();
        if (tipo == null || !TIPOS.contains(tipo)) {
            throw new NegocioException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FOTO_TIPO_INVALIDO", "Envie uma foto JPEG, PNG ou WebP", "arquivo");
        }
        limitar(usuarioId);
        GeminiFoto.Imagem img = gemini.melhorar(arquivo.getBytes(), tipo);
        return new ImagemResposta(Base64.getEncoder().encodeToString(img.dados()), img.tipo());
    }

    /** Protege a cota gratuita: no máximo 20 pedidos por hora por pessoa. */
    private synchronized void limitar(Long usuarioId) {
        Deque<Instant> fila = usos.computeIfAbsent(usuarioId, k -> new ArrayDeque<>());
        Instant corte = Instant.now().minus(Duration.ofHours(1));
        while (!fila.isEmpty() && fila.peekFirst().isBefore(corte)) {
            fila.pollFirst();
        }
        if (fila.size() >= MAX_POR_HORA) {
            throw new NegocioException(HttpStatus.TOO_MANY_REQUESTS, "IA_LIMITE_HORA",
                    "Você já pediu 20 melhorias na última hora. Tente de novo daqui a pouco.", null);
        }
        fila.addLast(Instant.now());
    }
}
