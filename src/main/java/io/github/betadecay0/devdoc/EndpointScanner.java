package io.github.betadecay0.devdoc;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 스프링에 등록된 @RequestMapping 을 읽어 {@link Endpoint} 목록으로 만든다.
 * <p>
 * 넥사크로 어노테이션(@ParamDataSet, @ParamVariable)은 클래스 이름으로만 감지하므로
 * 넥사크로 jar 가 없는 프로젝트에서도 빌드된다.
 *
 * @author 황선영
 */
public final class EndpointScanner {

	/** 세션/인증 객체 주입으로 보는 파라미터 어노테이션 이름 */
	private static final Set<String> SESSION_ANNOTATIONS =
			new HashSet<String>(Arrays.asList("Authentication", "AuthenticationPrincipal", "SessionAttribute"));

	/** 문서에서 숨길 필드 이름 */
	private static final Set<String> HIDDEN_FIELDS =
			new HashSet<String>(Arrays.asList("serialVersionUID", "rowType"));

	private EndpointScanner() {
	}

	/**
	 * @param mappings 스프링의 RequestMappingHandlerMapping 들
	 * @param keyword  패키지/클래스/URL 일부 (대소문자 무시). 비어 있으면 전체
	 */
	public static List<Endpoint> scan(Collection<RequestMappingHandlerMapping> mappings, String keyword) {
		Map<String, Endpoint> byUrl = new TreeMap<String, Endpoint>();

		for (RequestMappingHandlerMapping mapping : mappings) {
			for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mapping.getHandlerMethods().entrySet()) {
				HandlerMethod hm = e.getValue();
				if (hm.getBeanType() == DevDocController.class) {
					continue;
				}
				String className = hm.getBeanType().getName();
				for (String url : patternsOf(e.getKey())) {
					if (!matches(keyword, className, url) || byUrl.containsKey(url)) {
						continue;
					}
					byUrl.put(url, toEndpoint(url, e.getKey(), hm));
				}
			}
		}

		List<Endpoint> list = new ArrayList<Endpoint>(byUrl.values());
		list.sort(Comparator.comparing((Endpoint x) -> x.controller).thenComparing(x -> x.url));
		return list;
	}

	/**
	 * 검색어가 맞는지 (대소문자 무시, 일부만 넣어도 됨)
	 * <ul>
	 * <li>패키지/클래스 : com.example.board , BoardController</li>
	 * <li>URL 일부 : /board/list</li>
	 * <li>폴더 경로 : com/example/board</li>
	 * </ul>
	 */
	static boolean matches(String keyword, String className, String url) {
		if (keyword == null || keyword.trim().isEmpty()) {
			return true;
		}
		String raw = keyword.trim().toLowerCase();
		if (raw.startsWith("/")) {
			return url.toLowerCase().contains(raw);
		}
		String k = raw.replace('/', '.').replace('\\', '.');
		return className.toLowerCase().contains(k) || url.toLowerCase().contains(raw);
	}

	/** Spring 5.3 이상은 getPatternValues(), 그 이전은 getPatternsCondition() */
	@SuppressWarnings("deprecation")
	private static Set<String> patternsOf(RequestMappingInfo info) {
		try {
			return info.getPatternValues();
		} catch (NoSuchMethodError ignore) {
			return info.getPatternsCondition().getPatterns();
		}
	}

	private static Endpoint toEndpoint(String url, RequestMappingInfo info, HandlerMethod hm) {
		Endpoint ep = new Endpoint();
		ep.url = url;
		ep.controller = hm.getBeanType().getSimpleName();
		ep.method = hm.getMethod().getName();

		Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
		ep.httpMethods = methods.isEmpty() ? "ALL" : methods.toString();

		for (MethodParameter mp : hm.getMethodParameters()) {
			Endpoint.Input in = toInput(mp);
			if (in != null) {
				ep.inputs.add(in);
			} else if (isSession(mp)) {
				ep.session = true;
			}
		}
		return ep;
	}

	private static Endpoint.Input toInput(MethodParameter mp) {
		Annotation dataSet = findByName(mp, "ParamDataSet");
		if (dataSet != null) {
			Endpoint.Input in = typed(mp, Endpoint.Kind.DATASET);
			in.name = stringAttr(dataSet, "name", mp.getParameterName());
			in.required = boolAttr(dataSet, "required", true);
			return in;
		}

		Annotation variable = findByName(mp, "ParamVariable");
		if (variable != null) {
			Endpoint.Input in = new Endpoint.Input();
			in.kind = Endpoint.Kind.VARIABLE;
			in.name = stringAttr(variable, "name", mp.getParameterName());
			in.required = boolAttr(variable, "required", true);
			in.typeName = mp.getParameterType().getSimpleName();
			return in;
		}

		RequestBody body = mp.getParameterAnnotation(RequestBody.class);
		if (body != null) {
			Endpoint.Input in = typed(mp, Endpoint.Kind.BODY);
			in.name = "body";
			in.required = body.required();
			return in;
		}

		RequestParam param = mp.getParameterAnnotation(RequestParam.class);
		if (param != null && !Map.class.isAssignableFrom(mp.getParameterType())) {
			Endpoint.Input in = new Endpoint.Input();
			in.kind = Endpoint.Kind.PARAM;
			String n = !param.name().isEmpty() ? param.name() : param.value();
			in.name = !n.isEmpty() ? n : mp.getParameterName();
			in.required = param.required();
			in.typeName = mp.getParameterType().getSimpleName();
			return in;
		}
		return null;
	}

	/** VO 타입이면 필드 목록까지 채운다 */
	private static Endpoint.Input typed(MethodParameter mp, Endpoint.Kind kind) {
		Endpoint.Input in = new Endpoint.Input();
		in.kind = kind;

		Class<?> type = mp.getParameterType();
		boolean multiRow = Collection.class.isAssignableFrom(type);
		if (multiRow) {
			type = ResolvableType.forMethodParameter(mp).asCollection().resolveGeneric(0);
		}

		String suffix = multiRow ? " (여러 건)" : "";
		if (type == null) {
			in.typeName = "?" + suffix;
		} else if (Map.class.isAssignableFrom(type)) {
			in.typeName = "Map (필드 자유)" + suffix;
		} else {
			in.typeName = type.getSimpleName() + suffix;
			if (!isSimple(type)) {
				in.fields.addAll(fieldsOf(type));
			}
		}
		return in;
	}

	/** 부모 클래스 포함 필드 목록 (static 과 숨김 필드 제외) */
	static List<String[]> fieldsOf(Class<?> type) {
		List<Class<?>> chain = new ArrayList<Class<?>>();
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
			chain.add(0, c);	// 부모 필드부터
		}
		List<String[]> list = new ArrayList<String[]>();
		for (Class<?> c : chain) {
			for (Field f : c.getDeclaredFields()) {
				if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic() || HIDDEN_FIELDS.contains(f.getName())) {
					continue;
				}
				list.add(new String[] { f.getName(), f.getType().getSimpleName() });
			}
		}
		return list;
	}

	private static boolean isSimple(Class<?> type) {
		return type.isPrimitive() || type.getName().startsWith("java.");
	}

	private static boolean isSession(MethodParameter mp) {
		if (javaxSessionLike(mp.getParameterType())) {
			return true;
		}
		for (Annotation a : mp.getParameterAnnotations()) {
			if (SESSION_ANNOTATIONS.contains(a.annotationType().getSimpleName())) {
				return true;
			}
		}
		return false;
	}

	private static boolean javaxSessionLike(Class<?> type) {
		String n = type.getName();
		return n.endsWith(".HttpSession") || n.endsWith(".Principal") || n.endsWith(".Authentication");
	}

	private static Annotation findByName(MethodParameter mp, String simpleName) {
		for (Annotation a : mp.getParameterAnnotations()) {
			if (a.annotationType().getSimpleName().equals(simpleName)) {
				return a;
			}
		}
		return null;
	}

	private static String stringAttr(Annotation a, String attr, String fallback) {
		Object v = attr(a, attr);
		return (v instanceof String && !((String) v).isEmpty()) ? (String) v : fallback;
	}

	private static boolean boolAttr(Annotation a, String attr, boolean fallback) {
		Object v = attr(a, attr);
		return (v instanceof Boolean) ? (Boolean) v : fallback;
	}

	private static Object attr(Annotation a, String attr) {
		try {
			Method m = a.annotationType().getMethod(attr);
			return m.invoke(a);
		} catch (Exception e) {
			return null;
		}
	}
}
