package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

// 独立 JVM 不传地图或批次覆盖，实际验证程序默认的正式公共地图与 CORE_9。
public final class EnginePublicMapHttpProcess {
    public static void main(String[] args){
        String url=System.getenv("ES_PUBLIC_MAP_CHILD_URL");
        if(url==null || !url.matches("jdbc:mysql://127\\.0\\.0\\.1:33317/es_engine_isolated_[a-zA-Z0-9_]+(?:\\?.*)?"))throw new IllegalStateException("缺少核验后的隔离地址，禁止默认数据源");
        var source=new DriverManagerDataSource(url,"root","");var jdbc=new JdbcTemplate(source);
        if(jdbc.queryForObject("SELECT @@port",Integer.class)!=33317 || !jdbc.queryForObject("SELECT @@datadir",String.class).replace('\\','/').toLowerCase().startsWith("d:/es/target/isolated-mysql-") || !"InnoDB".equalsIgnoreCase(jdbc.queryForObject("SELECT @@default_storage_engine",String.class)))throw new IllegalStateException("隔离实例身份不符");
        EnginePublicMapHttpTest.Database.source=source;
        var context=new SpringApplicationBuilder(EsApplication.class,EnginePublicMapHttpTest.Database.class).run(
                "--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false",
                "--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200",
                "--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");
        System.out.println("PUBLIC_MAP_CHILD_PORT="+((WebServerApplicationContext)context).getWebServer().getPort());
    }
}
