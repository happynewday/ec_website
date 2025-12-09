package com.ec_website.ec_website.entrance.web;

import com.vs.sqlmapper.spring.DataSourceConfig;
import com.vs.sqlmapper.spring.scan.VSDaoBeanScan;
import com.vs.agent.TocoAgentInitializer;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;


@SpringBootApplication(scanBasePackages = {"com.ec_website", "com.vs"})
@VSDaoBeanScan(basePackages = {"com.vs","com.ec_website"})
@Import(DataSourceConfig.class)
@MapperScan("com.ec_website.**.persist.mapper.mybatis")
@EnableScheduling
public class AppApplication{

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(AppApplication.class);
        application.run(args);
    }
}
