import java.util.HashMap;

public class MFGetNrAdmAss implements MFGet {

	private static MFGetNrAdmAss mInstance=null;
	private MFGetNrAdmAss(){
		
	}
	
	public static MFGetNrAdmAss getInstance(){
		if(mInstance==null){
			mInstance = new MFGetNrAdmAss();
		}
		return mInstance;
	}
	
	@Override
	public String getData(HashMap<String, Object> requestParams) throws Exception {
		String hospitalId = (String) requestParams.get("hospitalid");
		String pid = (String) requestParams.get("pid");
		String bededt = (String) requestParams.get("bededt");

		pid = pid.trim();
		bededt = bededt.trim();

		String sql = "";
		sql += "select v95.pid, v95.bededt, v95.dx, v95.tel, v95.ad_path, v95.ad_method" + "\r\n";
		sql += "     , v95.ad_ad_tpr, v95.height, v95.job, v95.religion, v95.edu_l, v95.ad_obj" + "\r\n";
		sql += "     , v95.ill_st, v95.mj_dx, v95.so_desc, v95.old_ill, v95.fhx, v95.med_st" + "\r\n";
		sql += "     , v95.c_food, v95.c_anti, v95.anti, v95.pregnancy, v95.ad_op_his" + "\r\n";
		sql += "     , v95.respirator, v95.dong, v95.paralysis, v95.deformaition, v95.sight" + "\r\n";
		sql += "     , v95.hearing, v95.skin_st, v95.skin_color, v95.css, v95.css_st, v95.css_comm" + "\r\n";
		sql += "     , v95.css_emotion, v95.stool, v95.urin, v95.sleep, v95.algol, v95.smoking" + "\r\n";
		sql += "     , v95.evacuate, v95.bloodban, v95.svc_nm, v95.empid, a13.empnm" + "\r\n";
		sql += "  from tv95 v95 left join ta13 a13 on v95.empid = a13.empid" + "\r\n";
		sql += " where v95.pid = ?" + "\r\n";
		sql += "   and v95.bededt = ?" + "\r\n";

		SqlHelper sqlHelper = new SqlHelper(hospitalId.trim());

		HashMap<Integer, Object> param = new HashMap<Integer, Object>();
		param.put(1, pid);
		param.put(2, bededt);

		return sqlHelper.executeQuery(sql, param, null);
	}

}
