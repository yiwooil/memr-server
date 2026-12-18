import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.sql.SQLException;
import java.util.HashMap;

import org.json.JSONObject;
import org.json.JSONArray;

public class MFGetStructedText implements MFGet {
	private static MFGetStructedText mInstance=null;
	private MFGetStructedText(){
		
	}
	
	public static MFGetStructedText getInstance(){
		if(mInstance==null){
			mInstance = new MFGetStructedText();
		}
		return mInstance;
	}

	@Override
	public String getData(HashMap<String, Object> param) throws Exception {
		String hospitalId = (String)param.get("hospitalid");
		String docuType = (String)param.get("docu_type");
		if (docuType == null) docuType = "";
		
		String returnString = "";
		String apiKey = "";
		SqlHelper sqlHelper;

		new LogWrite().debugWrite(getClass().getSimpleName(), "getData", "docu_type=" + docuType + ", pid=" + param.get("pid") + ", bededt=" + param.get("bededt") + ", bdiv=" + param.get("bdiv") + ", wdate=" + param.get("wdate") + ", wtime=" + param.get("wtime"));
		
		try{
			// 공통: OpenAI API 키 조회
			sqlHelper = new SqlHelper(hospitalId);
			String sql = "select fld2qty, fld3qty from ta972 where prjcd ='odi'and frmnm ='c#_VER_CONFIG' and seq ='44'";
			String rsString = sqlHelper.executeQuery(sql);
			ResultSetHelper rs = new ResultSetHelper(rsString);
			if (rs.getRecordCount() > 0) {
				apiKey = rs.getString(0, "fld2qty") + rs.getString(0, "fld3qty"); 
			}
			
			// docu_type 별 분기 (기본: 간호기록 SOAP 구조화)
			if ("tpr".equalsIgnoreCase(docuType)) {
				returnString = getTPRStructedText(apiKey, param);
			} else {
				returnString = getNrChartStructedText(apiKey, param);
			}
		} catch (SQLException ex) {
			new LogWrite().errorWrite(getClass().getSimpleName(), "getData", "SQLException", ex.getLocalizedMessage());
			returnString = ExceptionHelper.toJSONString(ex);
		} catch (Exception ex) {
			new LogWrite().errorWrite(getClass().getSimpleName(), "getData", "Exception", ex.getLocalizedMessage());
			returnString = ExceptionHelper.toJSONString(ex);
		}
		return returnString;
	}

	/**
	 * 간호기록 평문을 S,O,A,P 형식으로 구조화한다. (docu_type 기본값)
	 */
	private String getNrChartStructedText(String apiKey, HashMap<String, Object> param) throws Exception {
		String hospitalId = (String)param.get("hospitalid");
		String userId = (String)param.get("userid");
		String pid = (String)param.get("pid");
		String bededt = (String)param.get("bededt");
		String bdiv = (String)param.get("bdiv");
		String wdate = (String)param.get("wdate");
		String wtime = (String)param.get("wtime");
		String originalText = (String)param.get("currenttext");
		

		//new LogWrite().debugWrite(getClass().getSimpleName(), "getData", "apiKey=" + apiKey);
		
		/* 이전내역이 있으나 없으나 결과는 동일하여 막음.
		if ("2".equalsIgnoreCase(bdiv)) {
			sql = "";
			sql += "select top 5 *" + "\n";
			sql += "  from tv92" + "\n";
			sql += " where pid='" + pid + "'" + "\n";
			sql += "   and bededt='" + bededt + "'" + "\n";
			sql += "   and (wdate<'" + wdate + "'" + "\n";
			sql += "       or wdate='" + wdate + "' and wtime<'" + wtime + "'" + "\n";
			sql += "       )" + "\n";
			sql += "   and isnull(result,'')<>''" + "\n";
			sql += " order by wdate desc, wtime desc" + "\n";
		} else {
			sql = "";
			sql += "select top 5 *" + "\n";
			sql += "  from te93" + "\n";
			sql += " where pid='" + pid + "'" + "\n";
			sql += "   and (wdate<'" + wdate + "'" + "\n";
			sql += "       or wdate='" + wdate + "' and wtime<'" + wtime + "'" + "\n";
			sql += "       )" + "\n";
			sql += "   and isnull(upddt,'')=''" + "\n";
			sql += "   and isnull(result,'')<>''" + "\n";
			sql += " order by wdate desc, wtime desc" + "\n";
		}
		//new LogWrite().debugWrite(getClass().getSimpleName(), "getData", "sql=" + sql);
		rsString = sqlHelper.executeQuery(sql);
		rs = new ResultSetHelper(rsString);
		long cnt = rs.getRecordCount();
		String previousText = "";
		if (cnt < 1) {
			previousText = "없음";
		} else {
		    StringBuilder prev = new StringBuilder();
		    for (int i = 0; i < cnt; i++) {
		        prev.append(rs.getString(i, "wdate")).append(" ")
		            .append(rs.getString(i, "wtime")).append("\n")
		            .append(rs.getString(i, "result")).append("\n");
		    }
		    previousText = prev.toString();
		}
		*/

		String previousText = "없음";
		
	    // OpenAI에 전달할 프롬프트
	    String prompt = "";
	    prompt += "역할:\n";
	    prompt += "당신은 한국어 의료기록 정리 보조 시스텝입니다.\n";
	    prompt += "규칙:\n";
	    prompt += "1.원문에 없는 사실을 추가하기 마세요.\n";
	    prompt += "2.다음 간호기록 원문을 S,O,A,P 형식의 JSON으로 구조화하세요.\n";
	    prompt += "3.반드시 JSON으로 출력하세요\n";
	    prompt += "4.키 이름은 정확히 S, O, A, P 만 사용하세요.\n";
	    prompt += "5.항목에 해당하는 내용이 없으면 빈 문자열로 만드세요.\n";
	    prompt += "6.출력은 자연스러운 한국어로 하고, 원문 의미를 보존하세요.\n";
	    prompt += "7.이전에 작성된 기록지가 있으면 참고하세요.\n";
	    prompt += "\n";
	    prompt += "[이전내용]\n";
	    prompt += previousText;
	    prompt += "\n";
	    prompt += "[원문]\n";
	    prompt += originalText;
	    prompt += "\n";
	    prompt += "[출력예시]\n";
	    prompt += "{\"S\":\"...\",\"O\":\"...\",\"A\":\"...\",\"P\":\"...\"}";
	    
	    //new LogWrite().debugWrite(getClass().getSimpleName(), "getData", "prompt=" + prompt);


	    String structuredTextJSON = callOpenAI(apiKey, prompt);
	    //new LogWrite().debugWrite(getClass().getSimpleName(), "getData", "structuredText=" + structuredText);
	    
		JSONArray result = new JSONArray();
		JSONArray status = new JSONArray();
		JSONArray rowData = new JSONArray();
		JSONObject columns = null;

	    try{
			String structuredText = "";
			
		    JSONObject json = new JSONObject(structuredTextJSON);
		    String S = json.optString("S", "");
		    String O = json.optString("O", "");
		    String A = json.optString("A", "");
		    String P = json.optString("P", "");
		    
		    if (!"".equalsIgnoreCase(S)) {
		    	structuredText += "S" + "\n";
		    	structuredText += S + "\n";
		    }
		    if (!"".equalsIgnoreCase(O)) {
		    	structuredText += "O" + "\n";
		    	structuredText += O + "\n";
		    }
		    if (!"".equalsIgnoreCase(A)) {
		    	structuredText += "A" + "\n";
		    	structuredText += A + "\n";
		    }
		    if (!"".equalsIgnoreCase(P)) {
		    	structuredText += "P" + "\n";
		    	structuredText += P + "\n";
		    }
		    
			columns = new JSONObject();	
			columns.put("result", structuredText);
			rowData.put(columns);
			
			columns = new JSONObject();
			columns.put("return_code", 1);
			columns.put("return_desc", "ok");
			status.put(columns);
			
	    } catch (Exception e) {
	    	// 오류를 반환한다.
			columns = new JSONObject();	
			columns.put("result", "");
			rowData.put(columns);
			
			columns = new JSONObject();
			columns.put("return_code", -1);
			columns.put("return_desc", e.getMessage());
			status.put(columns);
	    }
	    
		// 반환자료
		result.put(status);
		result.put(rowData);
		
		new LogWrite().debugWrite(getClass().getSimpleName(), "getNrChartStructedText", "result=" + result.toString());
		
		return result.toString();
	}


	/**
	 * 평문에서 체온, 맥박, 혈압, 호흡 수치를 분리한다. (docu_type = "tpr")
	 * 반환 키는 MFPutTpr 파라미터명과 동일 : tmp, pr, bpmax, bpmin, bp, rr
	 */
	private String getTPRStructedText(String apiKey, HashMap<String, Object> param) throws Exception {
		String originalText = (String)param.get("currenttext");
		
		// OpenAI에 전달할 프롬프트
		String prompt = "";
		prompt += "역할:\n";
		prompt += "당신은 간호기록에서 활력징후(TPR, 혈압) 수치만 추출하는 시스템입니다.\n";
		prompt += "\n";
		prompt += "규칙:\n";
		prompt += "1.원문에 적힌 수치만 추출하세요. 추측하거나 계산하거나 정상값을 채워 넣지 마세요.\n";
		prompt += "2.다음 표현을 같은 항목으로 인식하세요.\n";
		prompt += "  - 체온(tmp): 체온, BT, T, 열, temp (예: 36.8, 36.8도, 36도 8부 → 36.8)\n";
		prompt += "  - 맥박(pr): 맥박, PR, P, HR, 심박수, pulse (예: 88회, 88/min → 88)\n";
		prompt += "  - 혈압(bpmax/bpmin): 혈압, BP (예: 130/80, 130에 80, 130-80 → bpmax 130, bpmin 80)\n";
		prompt += "  - 호흡(rr): 호흡, RR, R, 호흡수 (예: 20회 → 20)\n";
		prompt += "3.SpO2, 혈당, 체중 등 위 네 가지가 아닌 수치는 무시하세요.\n";
		prompt += "4.같은 항목이 여러 번 나오면 가장 마지막에 측정된 값을 사용하세요.\n";
		prompt += "5.값은 단위 없이 숫자만 문자열로 넣으세요. 체온은 소수점을 유지하세요.\n";
		prompt += "6.혈압이 한 값만 있으면(예: 수축기만) 있는 값만 넣고 나머지는 빈 문자열로 두세요.\n";
		prompt += "7.해당 항목이 원문에 없으면 빈 문자열로 두세요.\n";
		prompt += "8.설명 없이 JSON 한 개만 출력하세요. 키는 정확히 tmp, pr, bpmax, bpmin, rr 만 사용하세요.\n";
		prompt += "\n";
		prompt += "[원문]\n";
		prompt += originalText;
		prompt += "\n";
		prompt += "\n";
		prompt += "[출력예시]\n";
		prompt += "원문: 오전 라운딩 시 BT 37.2도, 혈압 130에 85, 맥박 92회, 호흡 20회 측정함. SpO2 97%\n";
		prompt += "출력: {\"tmp\":\"37.2\",\"pr\":\"92\",\"bpmax\":\"130\",\"bpmin\":\"85\",\"rr\":\"20\"}\n";
		
		String structuredTextJSON = callOpenAI(apiKey, prompt);
		
		JSONArray result = new JSONArray();
		JSONArray status = new JSONArray();
		JSONArray rowData = new JSONArray();
		JSONObject columns = null;
		
		try{
			JSONObject json = new JSONObject(structuredTextJSON);
			String tmp   = json.optString("tmp", "");
			String pr    = json.optString("pr", "");
			String bpmax = json.optString("bpmax", "");
			String bpmin = json.optString("bpmin", "");
			String rr    = json.optString("rr", "");
			
			columns = new JSONObject();
			columns.put("tmp", tmp);
			columns.put("pr", pr);
			columns.put("bpmax", bpmax);
			columns.put("bpmin", bpmin);
			columns.put("bp", ("".equals(bpmax) && "".equals(bpmin)) ? "" : bpmax + "/" + bpmin);
			columns.put("rr", rr);
			rowData.put(columns);
			
			columns = new JSONObject();
			columns.put("return_code", 1);
			columns.put("return_desc", "ok");
			status.put(columns);
		} catch (Exception e) {
			// 오류를 반환한다.
			columns = new JSONObject();
			columns.put("tmp", "");
			columns.put("pr", "");
			columns.put("bpmax", "");
			columns.put("bpmin", "");
			columns.put("bp", "");
			columns.put("rr", "");
			rowData.put(columns);
			
			columns = new JSONObject();
			columns.put("return_code", -1);
			columns.put("return_desc", e.getMessage());
			status.put(columns);
		}
		
		// 반환자료
		result.put(status);
		result.put(rowData);
		
		new LogWrite().debugWrite(getClass().getSimpleName(), "getTPRStructedText", "result=" + result.toString());
		
		return result.toString();
	}
	
	/**
	 * OpenAI Responses API 를 호출하고 output_text 를 반환한다. (공통)
	 */
	private String callOpenAI(String apiKey, String prompt) throws Exception {
	    URL url = new URL("https://api.openai.com/v1/responses");
	    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
	    conn.setRequestMethod("POST");
	    conn.setDoOutput(true);
	    conn.setRequestProperty("Authorization", "Bearer " + apiKey);
	    conn.setRequestProperty("Content-Type", "application/json");

	    JSONObject openAiReq = new JSONObject();
	    openAiReq.put("model", "gpt-5-mini"); // 모델 : gpt-5-nano < gpt-5-mini < gpt-5 
	    openAiReq.put("input", prompt);

	    JSONObject reasoning = new JSONObject();
	    reasoning.put("effort", "minimal");     // 얼마나 깊게 생각할지 : minimal < low < medium < high
	    openAiReq.put("reasoning", reasoning);
	    
	    OutputStream os = conn.getOutputStream();
	    os.write(openAiReq.toString().getBytes("UTF-8"));
	    os.flush();
	    os.close();

	    BufferedReader br = new BufferedReader(
	            new InputStreamReader(
	                    conn.getResponseCode() >= 200 && conn.getResponseCode() < 300
	                            ? conn.getInputStream()
	                            : conn.getErrorStream(),
	                    "UTF-8"
	            )
	    );

	    String line;
	    StringBuilder openAiResText = new StringBuilder();
	    while ((line = br.readLine()) != null) {
	        openAiResText.append(line);
	    }
	    br.close();
	    conn.disconnect();

	    
	    JSONObject openAiRes = new JSONObject(openAiResText.toString());

	    String structuredTextJSON = "";

	    JSONArray outputArray = openAiRes.optJSONArray("output");
	    if (outputArray != null) {
	        for (int i = 0; i < outputArray.length(); i++) {
	            JSONObject outputItem = outputArray.optJSONObject(i);
	            if (outputItem == null) continue;

	            if ("message".equals(outputItem.optString("type"))) {
	                JSONArray contentArray = outputItem.optJSONArray("content");
	                if (contentArray == null) continue;

	                for (int j = 0; j < contentArray.length(); j++) {
	                    JSONObject contentItem = contentArray.optJSONObject(j);
	                    if (contentItem == null) continue;

	                    if ("output_text".equals(contentItem.optString("type"))) {
	                        structuredTextJSON = contentItem.optString("text", "");
	                        break;
	                    }
	                }
	            }

	            if (!"".equals(structuredTextJSON)) break;
	        }
	    }

	    return structuredTextJSON;
	}

}
