package io.github.betadecay0.devdoc.sample;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 테스트용 가짜 넥사크로 어노테이션.
 * DevDoc 은 클래스 이름(ParamDataSet)으로만 감지하므로 진짜 넥사크로 jar 없이도 동작을 확인할 수 있다.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface ParamDataSet {
	String name();

	boolean required() default true;
}
