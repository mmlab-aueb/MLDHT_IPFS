package common;

import java.math.BigInteger;

import peernet.core.CommonState;
/**
 * Variable LEVEL decides which logs will be printed
 * @author john
 *
 */
public class DHTLogger {
	
	private final static int ERROR = 3;
	private final static int WARNING = 2;
	private final static int INFO = 1; // used for printing metrics
	private final static int DEBUG = 0;
	
	private final static int LEVEL = 1; //only levels >=LEVEL will be printed
	private final static boolean FAST_OPERATION = true; //avoids some resource expensive operation, suggested only for running experiments
	
	private final static String ERRORmsg = "[ERROR]";
	private final static String INFOmsg = "[INFO]";
	private final static String WARNINGmsg = "[WARN]";
	private final static String DEBUGmsg = "[DEBUG]";
	
	static String S_STRING = "::";
	
	public static void logDebug(String id, String message) {
		if (DEBUG < LEVEL) {
			return;
		}
		String function = FAST_OPERATION? "disabled" : Thread.currentThread().getStackTrace()[2].getMethodName();
		int line = FAST_OPERATION? -1 : Thread.currentThread().getStackTrace()[2].getLineNumber();
		log(id, DEBUG, message, function, line);
	}
	
	public static void logError(String id, String message) {
		if (ERROR < LEVEL) {
			return;
		}
		String function = FAST_OPERATION? "disabled" : Thread.currentThread().getStackTrace()[2].getMethodName();
		int line = FAST_OPERATION? -1 :  Thread.currentThread().getStackTrace()[2].getLineNumber();
		log(id, ERROR, message, function, line);
	}
	
	public static void logWarning(String id, String message) {
		if (WARNING < LEVEL) {
			return;
		}
		String function = FAST_OPERATION? "disabled" : Thread.currentThread().getStackTrace()[2].getMethodName();
		int line =  FAST_OPERATION? -1 : Thread.currentThread().getStackTrace()[2].getLineNumber();
		log(id, WARNING, message, function, line);
	}
	
	public static void logInfo(String id, String message) {
		if (INFO < LEVEL) {
			return;
		}
		String function = FAST_OPERATION? "disabled" : Thread.currentThread().getStackTrace()[2].getMethodName();
		int line =  FAST_OPERATION? -1 :Thread.currentThread().getStackTrace()[2].getLineNumber();
		log(id, INFO, message, function, line);
	}
	
	/**
	 * YT: Have not implemented the handling of different levels yet..
	 * @param id
	 * @param level
	 * @param message
	 */
	private static void log(String id, int level, String message, String function_name, int linenum) {
		String msg ="";
		
		switch (level) {
			case DEBUG: msg=DEBUGmsg; break;
//			case DEBUG: return;//msg=DEBUGmsg; break;
			case INFO: msg=INFOmsg; break;
			case ERROR: msg=ERRORmsg; break;
			case WARNING: msg=WARNINGmsg; break;
			default:
				assert false: "DHTLogger::Unexpected logging level: "+level;	
		}
		System.out.println(CommonState.getTime()+S_STRING+msg+S_STRING+id+S_STRING+function_name+S_STRING+linenum+S_STRING+message);
	}

}
