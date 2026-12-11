package de.edameh.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class Utf8MaxBytesValidator implements
        ConstraintValidator<Utf8MaxBytes, String> {


    private int maxBytes;


    @Override
    public void initialize(Utf8MaxBytes annotation) {
        this.maxBytes = annotation.value();
    }

    @Override
    public boolean isValid(String wert,
                           ConstraintValidatorContext context
    ) {
        // Die Prüfung auf null übernimmt beispielsweise @NotBlank.
        if (wert == null) {
            return true;
        }

        return wert.getBytes(StandardCharsets.UTF_8).length
                <= maxBytes;
    }
}



