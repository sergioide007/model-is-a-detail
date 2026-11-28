package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.application.RuntimeService;
import java.time.Clock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class RuntimeModule {

    @Bean
    RuntimeService runtimeService(Clock clock, RuntimeProperties properties) {
        JvmRuntimeProbe probe = new JvmRuntimeProbe(clock, new CgroupMemory(CgroupMemory.CGROUP_V2));
        return new RuntimeService(probe, new Slf4jRuntimeJournal(), properties.pressureThreshold());
    }

    @Bean
    ApplicationListener<ApplicationReadyEvent> announceTheRuntimeOnceReady(RuntimeService runtime) {
        return _ -> runtime.announceStart();
    }
}
