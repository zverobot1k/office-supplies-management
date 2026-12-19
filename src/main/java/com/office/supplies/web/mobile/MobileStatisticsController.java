package com.office.supplies.web.mobile;

/* REST flow: Аналитика мобильного API: общая сводка с архивом и группировка по вычисляемому показателю. */

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/statistics")
@Tag(name = "Мобильная статистика")
@SecurityRequirement(name = "bearerAuth")
public class MobileStatisticsController {

    private final RequestExtrasRepository extrasRepository;

    public MobileStatisticsController(RequestExtrasRepository extrasRepository) {
        this.extrasRepository = extrasRepository;
    }

    @GetMapping("/overview")
    @Operation(summary = "Сводка для мобильной панели",
            description = "Всего, активные, архивные, с комментарием, сумма и средняя заявка.")
    public MobileDtos.StatsOverview overview() {
        return extrasRepository.overview();
    }

    @GetMapping("/total-buckets")
    @Operation(summary = "Группировка по вычисляемому показателю",
            description = "Распределение заявок по диапазонам итоговой суммы.")
    public List<MobileDtos.TotalBucket> totalBuckets() {
        return extrasRepository.totalBuckets();
    }
}
