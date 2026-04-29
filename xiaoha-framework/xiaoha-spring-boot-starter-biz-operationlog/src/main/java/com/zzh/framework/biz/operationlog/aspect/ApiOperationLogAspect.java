package com.zzh.framework.biz.operationlog.aspect;

import com.zzh.framework.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Collectors;

@Aspect
@Slf4j
public class ApiOperationLogAspect {
    /** 以自定义 @ApiOperationLog 注解为切点，凡是添加 @ApiOperationLog 的方法，都会执行环绕中的代码 */
    @Pointcut("@annotation(com.zzh.framework.biz.operationlog.aspect.ApiOperationLog)")
    public void apiOperationLog() {}
    //@Pointcut 这个注解 不能单独写在类上面，必须挂在一个方法上。
    //但我们不需要这个方法做任何事，所以就写一个空方法，专门用来放切点表达式。

    /**
     * 环绕
     * @param joinPoint
     * @return
     * @throws Throwable
     */
    @Around("apiOperationLog()")//环绕通知，引用上面定义的切点方法，直接写方法名就行
    public Object doAround(ProceedingJoinPoint joinPoint) throws Throwable {
        // 请求开始时间
        long startTime = System.currentTimeMillis();

        // 获取被请求的类和方法
        String className = joinPoint.getTarget()//获取目标对象（被代理的对象）
                .getClass().getSimpleName();//获取类的简单名称（不包含包名）
        String methodName = joinPoint.getSignature().getName();//获取方法名称

        // 请求入参
        Object[] args = joinPoint.getArgs();
        // 入参转 JSON 字符串
        String argsJsonStr = Arrays.stream(args)
                .map(toJsonStr())//对每个参数应用 JSON 转换函数
                .collect(Collectors.joining(", "));//将所有参数的 JSON 字符串用逗号和空格连接起来

        // 功能描述信息 调用私有方法获取注解中的描述信息
        String description = getApiOperationLogDescription(joinPoint);

        // 打印请求相关参数
        log.info("====== 请求开始: [{}], 入参: {}, 请求类: {}, 请求方法: {} =================================== ",
                description, argsJsonStr, className, methodName);

        // 执行切点方法
        Object result = joinPoint.proceed();//真正执行原始方法

        // 执行耗时
        long executionTime = System.currentTimeMillis() - startTime;

        // 打印出参等相关信息
        log.info("====== 请求结束: [{}], 耗时: {}ms, 出参: {} =================================== ",
                description, executionTime, JsonUtils.toJsonString(result));

        return result;
    }

    /**
     * 获取注解的描述信息
     * @param joinPoint
     * @return
     */
    private String getApiOperationLogDescription(ProceedingJoinPoint joinPoint) {
        // 1. 从 ProceedingJoinPoint 获取 MethodSignature
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();

        // 2. 使用 MethodSignature 获取当前被注解的 Method
        Method method = signature.getMethod();

        // 3. 从 Method 中提取 LogExecution 注解
        ApiOperationLog apiOperationLog = method.getAnnotation(ApiOperationLog.class);

        // 4. 从 LogExecution 注解中获取 description 属性
        return apiOperationLog.description();
    }

    /**
     * 转 JSON 字符串
     * @return
     */
    private Function<Object, String> toJsonStr() {//返回一个函数，这个函数可以将任意对象转换为 JSON 字符串
        //Function 就是把普通函数包装成一个对象，能赋值、能返回、能传参，晚点再执行。
        return JsonUtils::toJsonString;
        //输入：Object 类型的任意对象
        //输出：String 类型的字符串
    }
}
