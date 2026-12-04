package edu.scnu.campuswall.test.support;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

/** 复用正式业务和入口，仅将出站适配器替换为测试对象。 */
@TestConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
@ComponentScan(basePackages = {"edu.scnu.campuswall.domain", "edu.scnu.campuswall.cases", "edu.scnu.campuswall.trigger"},
        excludeFilters = @ComponentScan.Filter(type = org.springframework.context.annotation.FilterType.ASSIGNABLE_TYPE,
                classes = edu.scnu.campuswall.trigger.job.PostAuditJob.class))
@Import(MemoryAdapterTestConfiguration.class)
public class MemoryTestApplication {}
