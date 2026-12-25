package br.com.proceconta.portal.comum;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Registro inexistente ou fora do alcance do usuário: as duas situações respondem igual. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NaoEncontradoException extends RuntimeException {
}
