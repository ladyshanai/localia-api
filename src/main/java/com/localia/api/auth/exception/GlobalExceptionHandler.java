package com.localia.api.auth.exception;

import com.localia.api.business.exception.BusinessNotFoundException;
import com.localia.api.business.exception.BusinessPublicationException;
import com.localia.api.category.exception.CategoryNotFoundException;
import com.localia.api.common.storage.InvalidImageFileException;
import com.localia.api.item.exception.InvalidItemException;
import com.localia.api.item.exception.ItemNotFoundException;
import com.localia.api.order.exception.OrderConflictException;
import com.localia.api.order.exception.OrderNotFoundException;
import com.localia.api.payment.client.MercadoPagoException;
import com.localia.api.payment.exception.PaymentConflictException;
import com.localia.api.publicmenu.exception.PublicMenuNotFoundException;
import com.localia.api.table.exception.TableNameTakenException;
import com.localia.api.table.exception.TableNotFoundException;
import com.localia.api.team.exception.BusinessAccessDeniedException;
import com.localia.api.team.exception.TeamConflictException;
import com.localia.api.team.exception.TeamEntryNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(UserDisabledException.class)
    public ResponseEntity<Map<String, String>> handleUserDisabledException(
            UserDisabledException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(BusinessNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleBusinessNotFoundException(
            BusinessNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(BusinessPublicationException.class)
    public ResponseEntity<Map<String, String>> handleBusinessPublicationException(
            BusinessPublicationException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleCategoryNotFoundException(
            CategoryNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(InvalidItemException.class)
    public ResponseEntity<Map<String, String>> handleInvalidItemException(
            InvalidItemException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(ItemNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleItemNotFoundException(
            ItemNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(PublicMenuNotFoundException.class)
    public ResponseEntity<Map<String, String>> handlePublicMenuNotFoundException(
            PublicMenuNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(InvalidImageFileException.class)
    public ResponseEntity<Map<String, String>> handleInvalidImageFileException(
            InvalidImageFileException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(BusinessAccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleBusinessAccessDeniedException(
            BusinessAccessDeniedException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(TeamConflictException.class)
    public ResponseEntity<Map<String, String>> handleTeamConflictException(
            TeamConflictException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(TeamEntryNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleTeamEntryNotFoundException(
            TeamEntryNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(TableNameTakenException.class)
    public ResponseEntity<Map<String, String>> handleTableNameTakenException(
            TableNameTakenException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(TableNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleTableNotFoundException(
            TableNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(OrderConflictException.class)
    public ResponseEntity<Map<String, String>> handleOrderConflictException(
            OrderConflictException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleOrderNotFoundException(
            OrderNotFoundException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(PaymentConflictException.class)
    public ResponseEntity<Map<String, String>> handlePaymentConflictException(
            PaymentConflictException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("message", exception.getMessage()));
    }

    /** Mercado Pago no respondió o rechazó la consulta. El detalle técnico queda solo en el registro. */
    @ExceptionHandler(MercadoPagoException.class)
    public ResponseEntity<Map<String, String>> handleMercadoPagoException(MercadoPagoException exception) {
        log.warn("Mercado Pago: {}", exception.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("message", "No pudimos comunicarnos con Mercado Pago. Intentá de nuevo en unos segundos."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException exception
    ) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", "El archivo supera el tamaño máximo permitido de 5MB."));
    }
}
