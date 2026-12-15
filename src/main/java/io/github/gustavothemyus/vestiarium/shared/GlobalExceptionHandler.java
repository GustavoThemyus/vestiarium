package io.github.gustavothemyus.vestiarium.shared;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NegocioException.class)
    ResponseEntity<ErroResposta> negocio(NegocioException e) {
        return ResponseEntity.status(e.getStatus())
                .body(new ErroResposta(e.getCodigo(), e.getMessage(), e.getCampo()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErroResposta> corpoIlegivel(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErroResposta("VALIDACAO", "Corpo da requisição inválido", null));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<ErroResposta> arquivoGrande(org.springframework.web.multipart.MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ErroResposta("FOTO_GRANDE", "A foto passa de 1 MB", "arquivo"));
    }

    @ExceptionHandler(org.springframework.web.multipart.support.MissingServletRequestPartException.class)
    ResponseEntity<ErroResposta> semArquivo(org.springframework.web.multipart.support.MissingServletRequestPartException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErroResposta("FOTO_INVALIDA", "Envie a foto da peça", "arquivo"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErroResposta> validacao(MethodArgumentNotValidException e) {
        var erro = e.getBindingResult().getFieldError();
        String campo = erro != null ? erro.getField() : null;
        String msg = erro != null ? erro.getDefaultMessage() : "Dados inválidos";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErroResposta("VALIDACAO", msg, campo));
    }
}
