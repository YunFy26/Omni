package dev.omni.agent.infrastructure.persistence.mybatis;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!memory")
@MapperScan("dev.omni.agent.infrastructure.persistence.mybatis")
public class MyBatisPersistenceConfiguration {
}
