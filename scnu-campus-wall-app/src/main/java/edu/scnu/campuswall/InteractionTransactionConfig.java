package edu.scnu.campuswall;

import edu.scnu.campuswall.cases.community.impl.InteractionCaseImpl;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Role;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.interceptor.MatchAlwaysTransactionAttributeSource;
import org.springframework.transaction.interceptor.RuleBasedTransactionAttribute;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.lang.reflect.Method;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
@Profile("local")
class InteractionTransactionConfig {
    private static final Set<String> TRANSACTIONAL_METHODS = Set.of("like", "likeComment", "comment");

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    Advisor interactionTransactionAdvisor(PlatformTransactionManager transactionManager) {
        StaticMethodMatcherPointcut pointcut = new StaticMethodMatcherPointcut() {
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return InteractionCaseImpl.class.isAssignableFrom(targetClass)
                        && TRANSACTIONAL_METHODS.contains(method.getName());
            }
        };
        RuleBasedTransactionAttribute attribute = new RuleBasedTransactionAttribute();
        attribute.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        MatchAlwaysTransactionAttributeSource source = new MatchAlwaysTransactionAttributeSource();
        source.setTransactionAttribute(attribute);
        TransactionInterceptor interceptor = new TransactionInterceptor();
        interceptor.setTransactionManager(transactionManager);
        interceptor.setTransactionAttributeSource(source);
        return new DefaultPointcutAdvisor(pointcut, interceptor);
    }
}
