import java.sql.SQLException;
import java.util.HashMap;

public class MFGetEmpList implements MFGet {
	private static MFGetEmpList mInstance=null;
	private MFGetEmpList(){
		
	}
	
	public static MFGetEmpList getInstance(){
		if(mInstance==null){
			mInstance = new MFGetEmpList();
		}
		return mInstance;
	}

	@Override
	public String getData(HashMap<String, Object> param) throws Exception {
		String hospitalId = (String)param.get("hospitalid");
		
		SqlHelper sqlHelper;
		ResultSetHelper rs;
		String returnString;
		try {
			sqlHelper = new SqlHelper(hospitalId);
			//boolean interfaceTableYn=sqlHelper.getInterfaceTableYn();
			String sql="";
			sql = "select empid,empnm from ta13 order by case when empid like 'MMS%' then 1 else 0 end, empnm";

			String rsString=sqlHelper.executeQuery(sql);
			returnString=rsString;
		}catch(SQLException ex) {
			new LogWrite().errorWrite(getClass().getSimpleName(), "getData", "SQLException", ex.getLocalizedMessage());
			returnString=ExceptionHelper.toJSONString(ex);
		}catch(Exception ex) {
			new LogWrite().errorWrite(getClass().getSimpleName(), "getData", "Exception", ex.getLocalizedMessage());
			returnString=ExceptionHelper.toJSONString(ex);
		}
		return returnString;		
	}

}
