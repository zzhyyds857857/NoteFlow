package com.zzh.xiaohashu.user.biz;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.rules.DbColumnType;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.VelocityTemplateEngine;

public class CodeGenerator {

    public static void main(String[] args) {
        FastAutoGenerator.create(
                        "jdbc:mysql://192.168.100.128:3307/xiaohashu?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai",
                        "root",
                        "<REDACTED_MYSQL_PASSWORD>"
                )
                .globalConfig(builder -> {
                    builder.author("zzh")
                            .outputDir("D:/xiaohashu/xiaohashu/xiaohashu-user/xiaohashu-user-biz/src/main/java")
                            .commentDate("yyyy-MM-dd")
                            .disableOpenDir();
                })
                .packageConfig(builder -> {
                    builder.parent("com.zzh.xiaohashu.user.biz")
                            .entity("domain.dataobject")
                            .mapper("domain.mapper");
                })
                .strategyConfig(builder -> {
                    builder.addInclude("t_user")
                            .addTablePrefix("t_")
                            .entityBuilder()
                            .enableLombok()
                            .enableTableFieldAnnotation()
                            .logicDeleteColumnName("is_deleted")
                            .naming(NamingStrategy.underline_to_camel)
                            .columnNaming(NamingStrategy.underline_to_camel)
                            .formatFileName("%sDO")
                            .enableFileOverride()
                            .mapperBuilder()
                            .formatMapperFileName("%sDOMapper")
                            .enableFileOverride();
                })
                .templateEngine(new VelocityTemplateEngine())
                .execute();
    }
}
