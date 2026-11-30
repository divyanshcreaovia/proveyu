package com.proveyu.cxo.application;

import com.proveyu.cxo.domain.CxoModel.Benchmark;
import com.proveyu.cxo.domain.CxoModel.BenchmarkRow;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The NIRF / NAAC page downloads as PowerPoint and PDF (its tables once made the PowerPoint fail). */
class CxoReportTest {

    private final ReportExporter exporter = new ReportExporter();

    private Benchmark benchmark() {
        return new Benchmark(2026, List.of(2024, 2025, 2026),
                List.of(new BenchmarkRow("Students in the graduating batch", List.of("0", "0", "10"), null),
                        new BenchmarkRow("Students placed", List.of("0", "0", "3"), "accepted or joined")),
                List.of("Branch", "Students", "Placed", "Median CTC"),
                List.of(List.of("CSE", "6", "2", "8.5"), List.of("MECH", "4", "1", "10")),
                List.of("A note"));
    }

    @Test
    void benchmarkAsPowerPoint() throws Exception {
        byte[] pptx = exporter.pptx(exporter.fromBenchmark("Demo College", benchmark()));
        try (XMLSlideShow ppt = new XMLSlideShow(new ByteArrayInputStream(pptx))) {
            assertThat(ppt.getSlides()).hasSizeGreaterThanOrEqualTo(3); // cover + two tables
        }
    }

    @Test
    void benchmarkAsPdf() {
        byte[] pdf = exporter.pdf(exporter.fromBenchmark("Demo College", benchmark()));
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
    }
}
