package dev.miacademia.helpdesk.persistence;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wraps the DataSource and counts the statements that go through it. */
@Configuration(proxyBeanMethods = false)
class StatementCounter {

    private static final AtomicInteger COUNT = new AtomicInteger();

    /** The text of every prepared statement, in lower case. */
    private static final List<String> SQL = new CopyOnWriteArrayList<>();

    static List<String> sql() {
        return SQL;
    }

    static void reset() {
        SQL.clear();
        COUNT.set(0);
    }

    static int count() {
        return COUNT.get();
    }

    @Bean
    static BeanPostProcessor countStatements() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                return bean instanceof DataSource source ? counting(DataSource.class, source) : bean;
            }
        };
    }

    private static <T> T counting(Class<T> type, T target) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, arguments) -> {
            if (arguments != null && arguments.length > 0 && arguments[0] instanceof String sql) SQL.add(sql.toLowerCase());
            if (method.getName().startsWith("prepare") || method.getName().equals("createStatement")) COUNT.incrementAndGet();
            try {
                var result = method.invoke(target, arguments);
                return result instanceof Connection connection && !type.equals(Connection.class) ? counting(Connection.class, connection) : result;
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }));
    }
}
