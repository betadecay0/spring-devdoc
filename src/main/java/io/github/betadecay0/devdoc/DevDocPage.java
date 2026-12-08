package io.github.betadecay0.devdoc;

import java.util.ArrayList;
import java.util.List;

/**
 * API 문서 화면(HTML 한 장)을 만든다. 외부 CSS/JS 를 쓰지 않으므로 폐쇄망에서도 열린다.
 *
 * @author 황선영
 */
public final class DevDocPage {

	private DevDocPage() {
	}

	public static String render(String contextPath, String keyword, List<Endpoint> endpoints) {
		StringBuilder sb = new StringBuilder(32 * 1024);
		sb.append("<!DOCTYPE html><html lang=\"ko\"><head><meta charset=\"UTF-8\">")
		  .append("<title>DevDoc - API 문서</title><style>").append(CSS).append("</style></head><body>");

		sb.append("<header><h1>API 문서 <small>로컬 전용</small></h1>")
		  .append("<form method=\"get\"><input name=\"q\" placeholder=\"패키지 / 클래스 / URL 일부\" value=\"")
		  .append(esc(keyword)).append("\" size=\"36\"><button>검색</button></form></header>");

		sb.append("<nav><p class=\"count\">").append(endpoints.size()).append("개</p>");
		for (int i = 0; i < endpoints.size(); i++) {
			Endpoint ep = endpoints.get(i);
			DevDocSpec.Api spec = DevDocSpec.get(ep.url);
			sb.append("<a href=\"#ep").append(i).append("\">")
			  .append(esc(spec != null ? spec.summary : ep.method))
			  .append("<span>").append(esc(ep.url)).append("</span></a>");
		}
		if (endpoints.isEmpty()) {
			sb.append("<p class=\"empty\">찾은 엔드포인트가 없습니다.</p>");
		}
		sb.append("</nav><main>");

		for (int i = 0; i < endpoints.size(); i++) {
			card(sb, i, endpoints.get(i));
		}

		sb.append("</main><script>var CTX='").append(jsEsc(contextPath)).append("';").append(JS)
		  .append("</script></body></html>");
		return sb.toString();
	}

	private static void card(StringBuilder sb, int i, Endpoint ep) {
		DevDocSpec.Api spec = DevDocSpec.get(ep.url);
		Sample sample = sampleOf(ep, spec);

		sb.append("<section class=\"card\" id=\"ep").append(i).append("\">");
		sb.append("<h2>").append(esc(spec != null ? spec.summary : ep.method)).append("</h2>");
		sb.append("<div class=\"url\"><b>").append(esc(ep.httpMethods)).append("</b> <code>")
		  .append(esc(ep.url)).append("</code><span class=\"sig\">")
		  .append(esc(ep.controller)).append('.').append(esc(ep.method)).append("()</span>");
		if (ep.session) {
			sb.append("<span class=\"badge\">로그인 정보 사용</span>");
		}
		sb.append("</div>");
		sb.append("<input type=\"hidden\" id=\"url").append(i).append("\" value=\"").append(esc(ep.url)).append("\">")
		  .append("<input type=\"hidden\" id=\"ct").append(i).append("\" value=\"").append(esc(sample.contentType)).append("\">")
		  .append("<input type=\"hidden\" id=\"hm").append(i).append("\" value=\"").append(sample.httpMethod).append("\">");

		if (spec == null && needsSpec(ep)) {
			sb.append("<p class=\"warn\">필수값이 등록되지 않았습니다. <code>DevDocSpec.add(...)</code> 로 등록하세요.</p>");
		}

		for (Endpoint.Input in : ep.inputs) {
			sb.append("<h3>").append(label(in.kind)).append(" <code>").append(esc(in.name)).append("</code> <small>")
			  .append(esc(in.typeName)).append("</small></h3>");

			if (in.kind == Endpoint.Kind.PARAM || in.kind == Endpoint.Kind.VARIABLE) {
				String mark = spec != null ? markOf(spec, in.name) : (in.required ? "required" : "optional");
				sb.append("<table><tr><th>이름</th><th>타입</th><th>구분</th></tr><tr class=\"").append(mark)
				  .append("\"><td><code>").append(esc(in.name)).append("</code></td><td>").append(esc(in.typeName))
				  .append("</td><td>").append(markLabel(mark)).append("</td></tr></table>");
				continue;
			}
			if (in.fields.isEmpty()) {
				continue;
			}
			sb.append("<table><tr><th>필드</th><th>타입</th><th>구분</th></tr>");
			for (String[] f : in.fields) {
				String mark = spec != null ? markOf(spec, f[0]) : "unknown";
				sb.append("<tr class=\"").append(mark).append("\"><td><code>").append(esc(f[0])).append("</code></td><td>")
				  .append(esc(f[1])).append("</td><td>").append(markLabel(mark)).append("</td></tr>");
			}
			sb.append("</table>");
		}
		if (ep.inputs.isEmpty()) {
			sb.append("<p class=\"muted\">요청 입력 없음</p>");
		}

		if (spec != null) {
			sb.append("<dl><dt>응답</dt><dd>").append(esc(spec.out)).append("</dd>");
			if (spec.note != null && !spec.note.isEmpty()) {
				sb.append("<dt>주의</dt><dd>").append(esc(spec.note)).append("</dd>");
			}
			sb.append("</dl>");
		}

		sb.append("<details open><summary>직접 보내 보기 <small>").append(esc(sample.httpMethod)).append(" · ")
		  .append(esc(sample.contentType)).append("</small></summary>")
		  .append("<textarea id=\"req").append(i).append("\" spellcheck=\"false\">").append(esc(sample.body)).append("</textarea>")
		  .append("<div class=\"btns\"><button onclick=\"send(").append(i).append(")\">보내기</button>")
		  .append("<button class=\"sub\" onclick=\"copyReq(").append(i).append(")\">복사</button></div>")
		  .append("<div class=\"res\" id=\"sum").append(i).append("\"></div>")
		  .append("<pre id=\"res").append(i).append("\"></pre></details>");

		sb.append("</section>");
	}

	private static boolean needsSpec(Endpoint ep) {
		for (Endpoint.Input in : ep.inputs) {
			if (!in.fields.isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private static String label(Endpoint.Kind kind) {
		switch (kind) {
			case DATASET: return "DataSet";
			case VARIABLE: return "Variable";
			case BODY: return "Body (JSON)";
			default: return "Param";
		}
	}

	private static String markOf(DevDocSpec.Api spec, String field) {
		if (spec.required.contains(field)) {
			return "required";
		}
		if (spec.optional.contains(field)) {
			return "optional";
		}
		return "other";
	}

	private static String markLabel(String mark) {
		if ("required".equals(mark)) {
			return "<b>필수</b>";
		}
		if ("optional".equals(mark)) {
			return "선택";
		}
		if ("other".equals(mark)) {
			return "안 보내도 됨";
		}
		return "?";
	}

	/** "직접 보내 보기" 칸에 미리 채울 요청 */
	static final class Sample {
		String httpMethod;
		String contentType;
		String body;
	}

	static Sample sampleOf(Endpoint ep, DevDocSpec.Api spec) {
		Sample s = new Sample();
		s.httpMethod = "GET".equals(onlyMethod(ep)) ? "GET" : "POST";

		if (ep.has(Endpoint.Kind.DATASET) || ep.has(Endpoint.Kind.VARIABLE)) {
			s.httpMethod = "POST";
			s.contentType = "text/xml; charset=UTF-8";
			s.body = nexacroXml(ep, spec);
		} else if (ep.has(Endpoint.Kind.BODY)) {
			s.httpMethod = "POST".equals(s.httpMethod) ? defaultWrite(ep) : s.httpMethod;
			s.contentType = "application/json; charset=UTF-8";
			s.body = json(ep, spec);
		} else {
			s.contentType = "application/x-www-form-urlencoded; charset=UTF-8";
			s.body = form(ep);
		}
		return s;
	}

	/** 매핑된 메서드가 하나뿐이면 그 메서드, 아니면 null */
	private static String onlyMethod(Endpoint ep) {
		String m = ep.httpMethods;
		if (m == null || "ALL".equals(m) || m.contains(",")) {
			return null;
		}
		return m.replace("[", "").replace("]", "").trim();
	}

	private static String defaultWrite(Endpoint ep) {
		String only = onlyMethod(ep);
		return only != null ? only : "POST";
	}

	private static List<String> columns(Endpoint.Input in, DevDocSpec.Api spec) {
		List<String> cols = new ArrayList<String>();
		if (spec != null) {
			cols.addAll(spec.required);
			cols.addAll(spec.optional);
		} else {
			for (String[] f : in.fields) {
				cols.add(f[0]);
			}
		}
		return cols;
	}

	static String nexacroXml(Endpoint ep, DevDocSpec.Api spec) {
		StringBuilder params = new StringBuilder();
		StringBuilder datasets = new StringBuilder();
		for (Endpoint.Input in : ep.inputs) {
			if (in.kind == Endpoint.Kind.VARIABLE) {
				params.append("    <Parameter id=\"").append(in.name).append("\" type=\"STRING\"></Parameter>\n");
				continue;
			}
			if (in.kind != Endpoint.Kind.DATASET) {
				continue;
			}
			List<String> cols = columns(in, spec);
			datasets.append("  <Dataset id=\"").append(in.name).append("\">\n    <ColumnInfo>\n");
			for (String c : cols) {
				datasets.append("      <Column id=\"").append(c).append("\" type=\"STRING\" size=\"4000\"/>\n");
			}
			datasets.append("    </ColumnInfo>\n    <Rows>\n      <Row>\n");
			for (String c : cols) {
				datasets.append("        <Col id=\"").append(c).append("\"></Col>\n");
			}
			datasets.append("      </Row>\n    </Rows>\n  </Dataset>\n");
		}

		StringBuilder x = new StringBuilder();
		x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
		 .append("<Root xmlns=\"http://www.nexacroplatform.com/platform/dataset\">\n");
		if (params.length() == 0) {
			x.append("  <Parameters/>\n");
		} else {
			x.append("  <Parameters>\n").append(params).append("  </Parameters>\n");
		}
		return x.append(datasets).append("</Root>").toString();
	}

	static String json(Endpoint ep, DevDocSpec.Api spec) {
		for (Endpoint.Input in : ep.inputs) {
			if (in.kind != Endpoint.Kind.BODY) {
				continue;
			}
			List<String> cols = columns(in, spec);
			StringBuilder j = new StringBuilder("{\n");
			for (int i = 0; i < cols.size(); i++) {
				j.append("  \"").append(cols.get(i)).append("\": \"\"").append(i < cols.size() - 1 ? ",\n" : "\n");
			}
			return j.append("}").toString();
		}
		return "{}";
	}

	static String form(Endpoint ep) {
		StringBuilder f = new StringBuilder();
		for (Endpoint.Input in : ep.inputs) {
			if (in.kind == Endpoint.Kind.PARAM) {
				if (f.length() > 0) {
					f.append('&');
				}
				f.append(in.name).append('=');
			}
		}
		return f.toString();
	}

	static String esc(String s) {
		if (s == null) {
			return "";
		}
		StringBuilder b = new StringBuilder(s.length() + 16);
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			switch (c) {
				case '<': b.append("&lt;"); break;
				case '>': b.append("&gt;"); break;
				case '&': b.append("&amp;"); break;
				case '"': b.append("&quot;"); break;
				case '\'': b.append("&#39;"); break;
				default: b.append(c);
			}
		}
		return b.toString();
	}

	private static String jsEsc(String s) {
		return s == null ? "" : s.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\x3c");
	}

	private static final String CSS =
		"*{box-sizing:border-box}body{margin:0;font-family:'Malgun Gothic','Apple SD Gothic Neo',sans-serif;font-size:14px;color:#222;background:#f4f5f7}"
		+ "header{position:sticky;top:0;z-index:2;display:flex;align-items:center;justify-content:space-between;height:52px;padding:0 20px;background:#1f2d3d;color:#fff}"
		+ "header h1{margin:0;font-size:18px}header small{font-size:12px;color:#f6c343;margin-left:6px}"
		+ "header input{padding:6px 8px;border:0;border-radius:4px}header button{margin-left:4px}"
		+ "nav{position:fixed;top:52px;bottom:0;left:0;width:270px;overflow:auto;background:#fff;border-right:1px solid #ddd;padding:6px 0}"
		+ "nav .count{margin:4px 14px;color:#888;font-size:12px}"
		+ "nav a{display:block;padding:7px 14px;color:#222;text-decoration:none;border-left:3px solid transparent}"
		+ "nav a:hover{background:#eef3fb;border-left-color:#2f6fd6}nav a span{display:block;font-size:11px;color:#888;word-break:break-all}"
		+ "main{margin-left:270px;padding:16px 20px}"
		+ ".card{background:#fff;border:1px solid #dde1e6;border-radius:6px;padding:14px 18px;margin-bottom:18px;scroll-margin-top:64px}"
		+ ".card h2{margin:0 0 6px;font-size:17px}.card h3{margin:14px 0 6px;font-size:14px}.card h3 small{color:#888;font-weight:normal}"
		+ ".url{display:flex;flex-wrap:wrap;gap:8px;align-items:center}.url b{background:#2f6fd6;color:#fff;border-radius:3px;padding:1px 6px;font-size:12px}"
		+ ".url code{font-size:14px}.sig{color:#888;font-size:12px}.badge{background:#eaf6ec;color:#237a36;border-radius:3px;padding:1px 6px;font-size:12px}"
		+ "table{border-collapse:collapse;min-width:420px}th,td{border:1px solid #e3e6ea;padding:4px 10px;text-align:left}th{background:#f7f8fa}"
		+ "tr.required td{background:#fff4f2}tr.required b{color:#d33}tr.other td{color:#999}"
		+ "dl{display:grid;grid-template-columns:50px 1fr;gap:4px 8px;margin:12px 0 4px}dt{color:#888}dd{margin:0}"
		+ ".warn{background:#fff8e1;border:1px solid #f6c343;padding:6px 10px;border-radius:4px}.muted,.empty{color:#999;padding:0 14px}"
		+ "details{margin-top:12px}summary{cursor:pointer;color:#2f6fd6}summary small{color:#888}"
		+ "textarea{width:100%;height:200px;margin-top:8px;font-family:Consolas,monospace;font-size:12px;border:1px solid #ccd;border-radius:4px;padding:8px}"
		+ ".btns{margin:6px 0}button{padding:5px 14px;border:0;border-radius:4px;background:#2f6fd6;color:#fff;cursor:pointer}"
		+ "button.sub{background:#6b7785;margin-left:4px}"
		+ ".res{font-weight:bold;margin:4px 0}.res.ok{color:#237a36}.res.ng{color:#d33}"
		+ "pre{max-height:300px;overflow:auto;background:#1e1e1e;color:#ddd;padding:8px;border-radius:4px;font-size:12px;white-space:pre-wrap;word-break:break-all}"
		+ "pre:empty{display:none}";

	private static final String JS =
		"function v(id){return document.getElementById(id);}"
		+ "function pick(t,id){var m=t.match(new RegExp('id=\"'+id+'\"[^>]*>([^<]*)<'));return m?m[1]:null;}"
		+ "function send(i){"
		+ "var body=v('req'+i).value,url=CTX+v('url'+i).value,ct=v('ct'+i).value,hm=v('hm'+i).value;"
		+ "var sum=v('sum'+i),pre=v('res'+i);sum.className='res';sum.textContent='요청 중...';pre.textContent='';"
		+ "var opt={method:hm,credentials:'same-origin',headers:{'Content-Type':ct}};"
		+ "if(hm=='GET'){if(body)url+=(url.indexOf('?')<0?'?':'&')+body;}else{opt.body=body;}"
		+ "fetch(url,opt).then(function(r){return r.text().then(function(t){return {s:r.status,t:t};});})"
		+ ".then(function(r){var code=pick(r.t,'ErrorCode'),msg=pick(r.t,'ErrorMsg');"
		+ "var ok=r.s>=200&&r.s<300&&(code==null||code=='0');sum.className='res '+(ok?'ok':'ng');"
		+ "sum.textContent='HTTP '+r.s+(code!=null?' / ErrorCode '+code:'')+(msg?' / '+msg:'')+(r.s==405?' (HTTP 메서드나 URL 확인)':'');"
		+ "try{pre.textContent=JSON.stringify(JSON.parse(r.t),null,2);}catch(e){pre.textContent=r.t;}})"
		+ ".catch(function(e){sum.className='res ng';sum.textContent='실패 : '+e;});}"
		+ "function copyReq(i){var ta=v('req'+i);"
		+ "if(navigator.clipboard){navigator.clipboard.writeText(ta.value);}else{ta.select();document.execCommand('copy');}"
		+ "var sum=v('sum'+i);sum.className='res';sum.textContent='복사됨 (Content-Type : '+v('ct'+i).value+')';}";
}
