package com.proveyu.exam.application;

import com.proveyu.exam.domain.ExamModel.CycleKind;

final class ExamKindLabels {
    private ExamKindLabels() {}

    static String of(String kind) {
        try { return CycleKind.valueOf(kind).label(); } catch (IllegalArgumentException e) { return kind; }
    }
}
