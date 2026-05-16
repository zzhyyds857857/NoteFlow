package com.zzh.xiaohashu.user.relation.biz;

import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.FreemarkerTemplateEngine;

import java.util.HashMap;

/**
 * 代码生成器
 *
 * @author zzh
 * @date 2022/3/21
 */
public class CodeGenerator {

    public static void main(String[] args) {
        // XML 输出路径
        String xmlPath = "D:/xiaohashu/xiaohashu/xiaohashu-user-relation/xiaohashu-user-relation-biz/src/main/resources/mapper";
        
        FastAutoGenerator.create(
                        "jdbc:mysql://192.168.100.128:3307/xiaohashu?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai",
                        "root",
                        "<REDACTED_MYSQL_PASSWORD>"
                )
                .globalConfig(builder -> {
                    builder.author("zzh")
                            .outputDir("D:/xiaohashu/xiaohashu/xiaohashu-user-relation/xiaohashu-user-relation-biz/src/main/java")
                            .commentDate("yyyy-MM-dd")
                            .disableOpenDir();// 不自动打开文件夹
                })
                .packageConfig(builder -> {
                    builder.parent("com.zzh.xiaohashu.user.relation.biz")
                            .entity("domain.dataobject")// DO 放在这
                            .mapper("domain.mapper")// Mapper 放在这
                            .pathInfo(new HashMap<OutputFile, String>() {{
                                put(OutputFile.xml, xmlPath);
                            }});// 设置 XML 输出路径
                })
                .strategyConfig(builder -> {
                    builder.addInclude("t_fans", "t_following")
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
                            .formatXmlFileName("%sDOMapper")// XML 文件名
                            .enableFileOverride();
                })
                .templateConfig(builder -> {
                    builder.service(null)
                           .serviceImpl(null)
                           .controller(null);
                })
                .templateEngine(new FreemarkerTemplateEngine())
                .execute();
    }
}
