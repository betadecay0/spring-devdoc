package io.github.betadecay0.devdoc;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 소스에서 자동으로 알 수 없는 정보(필수값, 설명)를 손으로 등록하는 곳.
 * <p>
 * URL, 입력 이름, VO 필드는 {@link DevDocController} 가 스프링 매핑에서 자동으로 읽는다.
 * 여기에는 "무엇이 필수인지" 같은 사람의 지식만 적는다.
 *
 * <pre>
 * DevDocSpec.add("/board/write.do", "게시글 등록",
 *         DevDocSpec.cols("title", "content"),   // 필수
 *         DevDocSpec.cols("fileId"),             // 선택
 *         "등록된 게시글 ID",
 *         "로그인 필요");
 * </pre>
 *
 * @author 황선영
 */
public final class DevDocSpec {

	/** 엔드포인트 1개의 수동 스펙 */
	public static final class Api {
		public final String summary;
		public final List<String> required;
		public final List<String> optional;
		public final String out;
		public final String note;

		Api(String summary, String[] required, String[] optional, String out, String note) {
			this.summary = summary;
			this.required = Collections.unmodifiableList(Arrays.asList(required));
			this.optional = Collections.unmodifiableList(Arrays.asList(optional));
			this.out = out;
			this.note = note;
		}
	}

	private static final Map<String, Api> SPECS = new LinkedHashMap<String, Api>();

	private DevDocSpec() {
	}

	/** URL 로 스펙을 찾는다. 없으면 null */
	public static synchronized Api get(String url) {
		return SPECS.get(url);
	}

	/**
	 * 스펙 등록. 애플리케이션 시작 시(예: @PostConstruct, static 블록) 호출한다.
	 *
	 * @param url      매핑 URL (화면에 표시되는 값 그대로)
	 * @param summary  한 줄 설명
	 * @param required 필수 필드
	 * @param optional 선택 필드
	 * @param out      응답 설명
	 * @param note     주의사항
	 */
	public static synchronized void add(String url, String summary, String[] required, String[] optional,
			String out, String note) {
		SPECS.put(url, new Api(summary, required, optional, out, note));
	}

	/** 필드 이름 배열을 만드는 도우미 */
	public static String[] cols(String... names) {
		return names;
	}
}
