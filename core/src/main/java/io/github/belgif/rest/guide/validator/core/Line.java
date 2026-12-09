package io.github.belgif.rest.guide.validator.core;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.File;
import java.util.Objects;

@Getter
@EqualsAndHashCode
public class Line {

    private final File file;
    private final int lineNumber;

    @EqualsAndHashCode.Exclude
    @Setter
    private String fileName;

    public Line(File file, int lineNumber) {
        this.file = Objects.requireNonNull(file);
        this.lineNumber = lineNumber;
    }

    public String getFileName() {
        if (fileName == null) {
            return file.getName();
        }
        return fileName;
    }

    @Override
    public String toString() {
        return getFileName() + " - ln: " + lineNumber;
    }
}
