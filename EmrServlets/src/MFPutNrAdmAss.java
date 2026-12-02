import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;

public class MFPutNrAdmAss implements MFPut {
	private static final char ESIGN_KEY_SEPARATOR = '\u0015';

	private static final String[] FORM_COLUMNS = {
		"dx", "tel", "height", "job", "religion", "edu_l", "ad_obj", "ill_st",
		"mj_dx", "so_desc", "anti", "ad_op_his", "smoking", "svc_nm",
		"ad_path", "ad_method", "ad_ad_tpr", "old_ill", "fhx", "med_st",
		"c_food", "c_anti", "pregnancy", "respirator", "dong", "paralysis",
		"deformaition", "sight", "hearing", "skin_st", "skin_color", "css",
		"css_st", "css_comm", "css_emotion", "stool", "urin", "sleep", "algol",
		"evacuate", "bloodban", "empid"
	};

	private static MFPutNrAdmAss mInstance=null;
	private MFPutNrAdmAss(){
		
	}
	
	public static MFPutNrAdmAss getInstance(){
		if(mInstance==null){
			mInstance = new MFPutNrAdmAss();
		}
		return mInstance;
	}

	@Override
	public String putData(HashMap<String, Object> requestParams) throws Exception {
		Object hospitalIdParam = requestParams.get("hospitalid");
		Object pidParam = requestParams.get("pid");
		Object bededtParam = requestParams.get("bededt");
		String hospitalId = hospitalIdParam instanceof String ? ((String) hospitalIdParam).trim() : "";
		String pid = pidParam instanceof String ? ((String) pidParam).trim() : "";
		String bededt = bededtParam instanceof String ? ((String) bededtParam).trim() : "";

		try {
			LinkedHashMap<String, String> values = readFormValues(requestParams);
			SqlHelper sqlHelper = new SqlHelper(hospitalId);
			
			String sql = "select convert(char(8), getdate(), 112) as sysdt, replace(convert(char(8), getdate(), 108), ':', '') as systm";
			String result = sqlHelper.executeQuery(sql, null, null);
			ResultSetHelper records = new ResultSetHelper(result, false);
			String sysdt = records.getString(0, "sysdt");
			String systm = records.getString(0, "systm");

			String esignUseFg = getESignUseFg(sqlHelper);
			Connection connection = SqlHelper.getDataSource(sqlHelper.getDatabaseUrl()).getConnection();
			try {
				connection.setAutoCommit(false);
				boolean committed = false;
				try {
					saveAssessment(connection, pid, bededt, values, sysdt, systm);
					if ("4".equals(esignUseFg)) {
						prepareESign(connection, pid, bededt, values.get("empid"), sysdt, systm);
					}
					connection.commit();
					committed = true;
				} finally {
					if (!committed) {
						connection.rollback();
					}
				}
			} finally {
				connection.close();
			}
			return "Y";
		} catch (IllegalArgumentException e) {
			return ExceptionHelper.toJSONString(-1, e.getMessage());
		} catch (SQLException e) {
			new LogWrite().errorWrite(getClass().getSimpleName(), "putData", "SQLException",
					"SQLState=" + e.getSQLState() + ", errorCode=" + e.getErrorCode());
			return ExceptionHelper.toJSONString(-1, "간호정보조사지 저장 중 오류가 발생했습니다.");
		}
	}

	private static LinkedHashMap<String, String> readFormValues(HashMap<String, Object> requestParams) {
		LinkedHashMap<String, String> values = new LinkedHashMap<String, String>();
		for (String column : FORM_COLUMNS) {
			Object value = requestParams.get(column);
			values.put(column, (String) value);
		}
		return values;
	}

	private static String getESignUseFg(SqlHelper sqlHelper) throws Exception {
		String ret = "";
		String sql = "select isnull(fld2qty,'') esign_use_fg" + "\r\n"
				   + "  from ta88" + "\r\n"
				   + " where mst1cd = 'A'" + "\r\n"
				   + "   and mst2cd = 'HOSPITAL'" + "\r\n"
				   + "   and mst3cd = '57'" + "\r\n"
				   + "   and has_dbaccess(N'ESIGN') = 1" + "\r\n";
		String result = sqlHelper.executeQuery(sql, null, null);
		ResultSetHelper records = new ResultSetHelper(result, false);
		if (records.getRecordCount() > 0) {
			ret = records.getString(0, "esign_use_fg").trim();
		}
		return ret;
	}

	private static void saveAssessment(Connection connection, String pid, String bededt, LinkedHashMap<String, String> values, String sysdt, String systm) throws SQLException {
		boolean exists = assessmentExists(connection, pid, bededt);
		StringBuilder sql = new StringBuilder();
		if (exists) {
			sql.append("update tv95 ")
			   .append("set ");
			for (String column : values.keySet()) {
				sql.append(column).append(" = ?, ");
			}
			sql.append("sysdt = ?, systm = ? where pid = ? and bededt = ?");
		} else {
			sql.append("insert into tv95 (");
			for (String column : values.keySet()) {
				sql.append(column).append(", ");
			}
			sql.append("sysdt, systm, ")
			   .append("pid, bededt, ")
			   .append("wdate, wtime)")
			   .append("values (");
			for (int i = 0; i < values.size(); i++) {
				sql.append("?, ");
			}
			sql.append("?, ?, ?, ?, ?, ?)");
		}

		PreparedStatement statement = connection.prepareStatement(sql.toString());
		try {
			int index = 1;
			for (String value : values.values()) {
				statement.setString(index++, value);
			}
			statement.setString(index++, sysdt);
			statement.setString(index++, systm);
			statement.setString(index++, pid);
			statement.setString(index++, bededt);
			if (!exists) {
				statement.setString(index++, bededt);
				statement.setString(index, systm.substring(0, 4));
			}
			if (statement.executeUpdate() != 1) {
				throw new SQLException("Expected exactly one TV95 row to be saved.");
			}
		} finally {
			statement.close();
		}
	}

	// ESignVer2::GetAuthRecord와 같은 XML 문자열을 서명 대기 항목에 저장한다.
	private static void prepareESign(Connection connection, String pid, String bededt, String empid, String sysdt, String systm) throws SQLException {
		String sql = "select (select * from TV95 where PID = ? and BEDEDT = ? for xml auto) as tabledata";
		String tableData;
		PreparedStatement snapshot = connection.prepareStatement(sql);
		try {
			snapshot.setString(1, pid);
			snapshot.setString(2, bededt);
			ResultSet result = snapshot.executeQuery();
			try {
				if (!result.next()) {
					throw new SQLException("TV95 electronic signature snapshot is missing.");
				}
				tableData = result.getString("tabledata");
				if (tableData == null || tableData.isEmpty()) {
					throw new SQLException("TV95 electronic signature snapshot is empty.");
				}
			} finally {
				result.close();
			}
		} finally {
			snapshot.close();
		}

		BigDecimal hdid = insertESignKey(connection, sysdt, systm, empid);
		sql = "insert into ESIGN.dbo.TESIGN_Prep"
				+ " (HDID, TABLENM, TABLEKEY, TABLEDATA, SIGNFG, USERID, SYSDT, SYSTM, ESIGN_VER)"
				+ " values (?, 'TV95', ?, ?, 'N', ?, ?, ?, '3')";
		PreparedStatement preparation = connection.prepareStatement(sql);
		try {
			preparation.setBigDecimal(1, hdid);
			preparation.setString(2, pid + ESIGN_KEY_SEPARATOR + bededt);
			preparation.setString(3, tableData);
			preparation.setString(4, empid);
			preparation.setString(5, sysdt);
			preparation.setString(6, systm);
			if (preparation.executeUpdate() != 1) {
				throw new SQLException("Unable to insert the TV95 electronic signature preparation.");
			}
		} finally {
			preparation.close();
		}

		sql = "insert into ESIGN.dbo.TESIGN_Prep_Img (HDID, IMAGE_DATA) values (?, null)";
		PreparedStatement image = connection.prepareStatement(sql);
		try {
			image.setBigDecimal(1, hdid);
			if (image.executeUpdate() != 1) {
				throw new SQLException("Unable to insert the TV95 electronic signature image row.");
			}
		} finally {
			image.close();
		}
	}

	private static BigDecimal insertESignKey(Connection connection, String sysdt, String systm, String empid) throws SQLException {
		String sql = "insert into ESIGN.dbo.TESIGN_PrepK (CREDT, CRETM, EMPID) values (?, ?, ?); "
				   + "select scope_identity() as esignid";
		PreparedStatement statement = connection.prepareStatement(sql);
		try {
			statement.setString(1, sysdt);
			statement.setString(2, systm);
			statement.setString(3, empid);

			boolean hasResult = statement.execute();
			while (!hasResult && statement.getUpdateCount() != -1) {
				hasResult = statement.getMoreResults();
			}
			if (!hasResult) {
				throw new SQLException("TV95 electronic signature key was not generated.");
			}
			ResultSet keys = statement.getResultSet();
			try {
				BigDecimal hdid = keys.next() ? keys.getBigDecimal("esignid") : null;
				if (hdid == null) {
					throw new SQLException("TV95 electronic signature key was not generated.");
				}
				return hdid;
			} finally {
				keys.close();
			}
		} finally {
			statement.close();
		}
	}

	private static boolean assessmentExists(Connection connection, String pid, String bededt) throws SQLException {
		// 기존 행과 신규 행의 키 범위를 쓰기 완료 시점까지 잠근다.
		String sql = "select 1 from tv95 with (updlock, holdlock) where pid = ? and bededt = ?";
		PreparedStatement statement = connection.prepareStatement(sql);
		try {
			statement.setString(1, pid);
			statement.setString(2, bededt);
			ResultSet result = statement.executeQuery();
			try {
				if (!result.next()) {
					return false;
				}
				return true;
			} finally {
				result.close();
			}
		} finally {
			statement.close();
		}
	}

}
