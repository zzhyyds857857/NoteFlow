package com.zzh.xiaohashu.user.biz;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.VelocityTemplateEngine;

/**
 * 代码生成器
 *
 * @author zzh
 * @date 2022/3/21
 */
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
                            .disableOpenDir();// 不自动打开文件夹
                })
                .packageConfig(builder -> {
                    builder.parent("com.zzh.xiaohashu.user.biz")
                            .entity("domain.dataobject")// DO 放在这
                            .mapper("domain.mapper");// Mapper 放在这
                })
                .strategyConfig(builder -> {
                    builder.addInclude("t_user", "t_role", "t_permission", "t_user_role_rel")
                            .addTablePrefix("t_")// 去掉表前缀 t_
                            .entityBuilder()
                            .enableLombok()// 开启 lombok
                            .enableTableFieldAnnotation()
                            .logicDeleteColumnName("is_deleted")// 逻辑删除字段
                            .naming(NamingStrategy.underline_to_camel)
                            .columnNaming(NamingStrategy.underline_to_camel)
                            .formatFileName("%sDO")// UserDO
                            .enableFileOverride()
                            .mapperBuilder()
                            .formatMapperFileName("%sDOMapper")// UserDOMapper
                            .enableFileOverride();
                })
                .templateConfig(builder -> {
                    builder.xml(null)
                           .service(null)
                           .serviceImpl(null)
                           .controller(null);
                })
                .templateEngine(new VelocityTemplateEngine())
                .execute();
    }
}
