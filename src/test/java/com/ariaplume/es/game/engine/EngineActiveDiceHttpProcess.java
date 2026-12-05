package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

// 仅供真实 HTTP 隔离测试重启独立 JVM，永不初始化或连接运行库。
public final class EngineActiveDiceHttpProcess {
    public static void main(String[] args) {
        String url=System.getenv("ES_ACTIVE_DICE_CHILD_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:33317/es_engine_isolated_[a-zA-Z0-9_]+(?:\\?.*)?"))throw new IllegalStateException("拒绝非隔离子进程地址");
        var source=new DriverManagerDataSource(url,"root","");var jdbc=new JdbcTemplate(source);
        if(jdbc.queryForObject("SELECT @@port",Integer.class)!=33317
                || !jdbc.queryForObject("SELECT @@datadir",String.class).replace('\\','/').toLowerCase(java.util.Locale.ROOT).startsWith("d:/es/target/isolated-mysql-")
                || !"InnoDB".equalsIgnoreCase(jdbc.queryForObject("SELECT @@default_storage_engine",String.class)))throw new IllegalStateException("隔离实例身份不符");
        EngineActiveDiceHttpTest.Database.source=source;
        var context=new SpringApplicationBuilder(EsApplication.class,EngineActiveDiceHttpTest.Database.class).run(
                "--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.engine.map-id=900001",
                "--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200",
                "--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");
        System.out.println("ACTIVE_DICE_CHILD_PORT="+((WebServerApplicationContext)context).getWebServer().getPort());
    }
}
