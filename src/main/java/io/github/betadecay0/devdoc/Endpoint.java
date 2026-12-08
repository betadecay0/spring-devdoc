package io.github.betadecay0.devdoc;

import java.util.ArrayList;
import java.util.List;

/**
 * 화면에 그릴 엔드포인트 1개.
 *
 * @author 황선영
 */
public final class Endpoint {

	/** 요청 입력의 종류 */
	public enum Kind {
		/** 넥사크로 @ParamDataSet (XML 데이터셋) */
		DATASET,
		/** 넥사크로 @ParamVariable */
		VARIABLE,
		/** 스프링 @RequestBody (JSON) */
		BODY,
		/** 스프링 @RequestParam */
		PARAM
	}

	/** 요청 입력 1개 */
	public static final class Input {
		public Kind kind;
		public String name;
		public String typeName;
		public boolean required;
		/** {필드명, 타입} */
		public final List<String[]> fields = new ArrayList<String[]>();
	}

	public String url;
	public String controller;
	public String method;
	public String httpMethods;
	/** 인증/세션 객체를 주입받는지 */
	public boolean session;
	public final List<Input> inputs = new ArrayList<Input>();

	public boolean has(Kind kind) {
		for (Input in : inputs) {
			if (in.kind == kind) {
				return true;
			}
		}
		return false;
	}
}
