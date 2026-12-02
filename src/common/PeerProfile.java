package common;

import java.util.Vector;

import peernet.core.CommonState;


/**
 * This class describes the sessions of user, documenting the time it becomes active and offline.
 * @author john
 *
 */
public class PeerProfile {
	
	public enum ChurnEvent {ON, OFF}

	private Vector <Long> churnEventTime; // TODO could change to queue
	private Vector <ChurnEvent> typeOfEvent; // TODO could change to queue
	private int locationCode;
	private float churnrate; //churnrate = %reliability / #session, E (0,100], describes the intensity of churn for the peer
	private long cummulativeTime; // the overall time the peer will be up during the experiment
	
	public PeerProfile (){
		churnEventTime = new Vector();
		typeOfEvent = new Vector();
		churnrate = -1;
		cummulativeTime=0L;
	}

	public void addChurnEventTime(Long t, ChurnEvent e) {
		assert (typeOfEvent.isEmpty() || typeOfEvent.lastElement() != e) : "Error, can not add the same churn event type consequently";	
		if (!churnEventTime.isEmpty()) {
			assert (t>churnEventTime.lastElement()): "Error, next event time is before last event time";
		}
		if (e == ChurnEvent.OFF && !churnEventTime.isEmpty()) {
			cummulativeTime+= t-churnEventTime.lastElement();
		}
		churnEventTime.add(t);
		typeOfEvent.add(e);
		locationCode = -1;
	}
	
	public void setChurnrate(float chrate) {
		this.churnrate = chrate; 
	}
	
	public float getChurnrate() {
		return churnrate;
	}
	
	public Vector <Long> getChurnEventTime() {
		return churnEventTime;
	}
	/**
	 * Given current execution time, returns the next event for the node.
	 * Is also removes passed events.
	 * @return
	 */
	private Long getNextChurnEventTime() {
		Long currentTime = CommonState.getTime();		
		for (int i=0;i<churnEventTime.size();i++) {
			if (currentTime>churnEventTime.get(i)) {
				//remove passed events
				churnEventTime.remove(i);
				typeOfEvent.remove(i);
				--i;
			}else
				return churnEventTime.get(i);
		}
		return -1L;
	}
	
	
	
	public void setLocationCode(int l) {
		locationCode = l;
	}

	public int getLocationCode() {
		return locationCode;
	}
	
	/**
	 * Finds the type of the next churn event and returns the opposite, 
	 * i.e., if next event type is ON, it deduces that current state if OFF and vice versa
	 * TODO remove passed events
	 * It also removes past event types, to save some memory
	 * @return
	 */
	public boolean isActive() {
		Long currentTime = CommonState.getTime();	
		for (int i=0;i<churnEventTime.size();i++) {
			if (currentTime == 0 && churnEventTime.get(i) ==0) {
				if (typeOfEvent.get(i)== ChurnEvent.ON)
					return true;
				else
					return false;
			}
			else if (currentTime<=churnEventTime.get(i)) { // return the opposite of next/coming event
				if (typeOfEvent.get(i)== ChurnEvent.ON)
					return false;
				else
					return true;
			}
		}
		// in case last event is before exp end, keep the state of last scheduled Event
		if (!churnEventTime.isEmpty()) {
			if (typeOfEvent.lastElement()== ChurnEvent.ON)
				return true;
			else
				return false;
		}
			
		return true; //backwards compatibility; if vector is empty then no churn events are defined
	}
	
	public String toString() {
		String s = "|| location: "+locationCode + " Events: ";
		for (int i=0;i<churnEventTime.size();i++) {
			s+=churnEventTime.get(i)+" ";
		}
		s+="||";
		return s;
	}
	
	public boolean willBeActiveAtTime(Long givenTime ) {
		for (int i=0;i<churnEventTime.size();i++) {
			if (givenTime <=churnEventTime.get(i)) { // return the opposite of next/coming event
				if (typeOfEvent.get(i)== ChurnEvent.ON)
					return false;
				else
					return true;
			}
		}
		// if givenTime is after last event time
		if ( givenTime> churnEventTime.lastElement() && typeOfEvent.lastElement() == ChurnEvent.OFF){
			return false;
		}
		assert(false): "I should not have ended-up here: search for time: "+givenTime+" || last event time: "+churnEventTime.lastElement();
		return false;
	}
	
	
	public Long getCummulativeUptime() {
		assert (cummulativeTime>0);
		return cummulativeTime;
	}
}
