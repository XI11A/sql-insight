package io.sqlinsight.starter.aspect;

import io.sqlinsight.annotations.DisableQueryTracking;
import io.sqlinsight.annotations.QueryLabel;
import io.sqlinsight.annotations.QueryTrace;
import io.sqlinsight.annotations.SlowQueryAlert;
import io.sqlinsight.core.context.QueryContext;
import io.sqlinsight.starter.SqlInsightAutoConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.repository.Repository;

import static org.assertj.core.api.Assertions.assertThat;

class SqlInsightAspectTest {

    @AfterEach
    void tearDown() {
        QueryContext.clear();
    }

    @Test
    void preservesOuterQueryTraceContextAcrossNestedRepositoryCalls() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        AopAutoConfiguration.class,
                        SqlInsightAutoConfiguration.class
                ))
                .withBean(FakeRepository.class, FakeRepository::new)
                .withBean(SampleService.class, SampleService::new)
                .withPropertyValues("sql-insight.banner.mode=off")
                .run(context -> {
                    SampleService service = context.getBean(SampleService.class);
                    FakeRepository repo = context.getBean(FakeRepository.class);

                    service.outerTracedWithRepo(repo);

                    assertThat(QueryContext.getActiveMethodClass()).isNull();
                    assertThat(QueryContext.getCurrentLabel()).isNull();
                });
    }

    static class FakeRepository implements Repository<Object, Long> {
        String findOne() {
            assertThat(QueryContext.getActiveMethodClass()).contains("FakeRepository");
            assertThat(QueryContext.getActiveMethodName()).isEqualTo("findOne");
            return "ok";
        }
    }

    static class SampleService {
        @QueryTrace("Outer Flow")
        void outerTracedWithRepo(FakeRepository repo) {
            assertThat(QueryContext.getActiveMethodClass()).contains("SampleService");
            assertThat(QueryContext.getActiveMethodName()).isEqualTo("outerTracedWithRepo");
            assertThat(QueryContext.getCurrentLabel()).isEqualTo("Outer Flow");

            repo.findOne();

            // Outer context must be restored after inner repository call finishes
            assertThat(QueryContext.getActiveMethodClass()).contains("SampleService");
            assertThat(QueryContext.getActiveMethodName()).isEqualTo("outerTracedWithRepo");
            assertThat(QueryContext.getCurrentLabel()).isEqualTo("Outer Flow");
        }

        @QueryLabel("Custom Label")
        @SlowQueryAlert(threshold = 25)
        @DisableQueryTracking
        void annotatedHelpers() {
        }
    }
}
