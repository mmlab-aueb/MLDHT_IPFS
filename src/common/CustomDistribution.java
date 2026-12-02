package common;

import java.util.Arrays;
import java.util.Vector;

/*
 * Simple representation of a hardcoded/parsed distribution
 * Its an array of 100 positions, each representing a different percentile and specifying a related value.
 * 
 * The interesting function of this class is get() which generates the value when the specific percentile is not given.
 */

public class CustomDistribution {
	
	static float UNDEFINED_VALUE = Float.MAX_VALUE;
	float[] values;
	public CustomDistribution() {
		values = new float[101];
		Arrays.fill(values, UNDEFINED_VALUE);
		}
	
	public void set(int pos, float val) {
		if (val == UNDEFINED_VALUE)
			val -= 0.0001;
		values [pos] = val;
	}
	
	/**
	 * pos is percentile f.i., "53" stands for 53rd percentile, which can be found in the 53rd position of the array
	 * @param pos
	 * @return
	 */
	public float get(int pos) {
		if (values[pos] != UNDEFINED_VALUE)
			return values[pos];
		//if value is undefined generate the value by mixing (linearly) the previous and next defined percentiles
		//find previous defined percentile
		float prevValue = UNDEFINED_VALUE;
		int prevPos = -1;
		for (int i=pos; i>=0; i-- ) {
			if (values[i] != UNDEFINED_VALUE) {
				prevValue = values[i];
				prevPos = i;
				break;
			}
		}
		//find next defined percentile
		float nextValue = UNDEFINED_VALUE;
		int nextPos = -1;
		for (int i=pos; i<values.length; i++ ) {
			if (values[i] != UNDEFINED_VALUE) {
				nextValue = values[i];
				nextPos = i;
				break;
			}
		}
		assert ((prevValue != UNDEFINED_VALUE ) || (nextValue != UNDEFINED_VALUE)) : "Error, Distribution is empty. Exiting";
		
		if (prevValue == UNDEFINED_VALUE ) {
			return nextValue;
		}else if (nextValue == UNDEFINED_VALUE ) {
			return prevValue;
		}else {
			// generate the value as if the distribution was linear among the two defined points. 
			float distToNext = nextPos - pos;
			float distToPrev = pos - prevPos;
			float ratioNext = distToPrev / (distToNext+distToPrev);
			float ratioPrev = distToNext / (distToNext+distToPrev);
			return (nextValue*ratioNext+prevValue*ratioPrev);
		}
	}
	
	/*
	 * Returns the Defined position-value that describe the distribution
	 */
	public int[][] getDefinedValues(){
		int [][] defined;
		Vector <Integer> positions = new Vector<Integer>();
		Vector <Integer> definedvalues = new Vector<Integer>();
		for (int i =0; i< 101; i++) {
			if (values[i] != UNDEFINED_VALUE) {
				positions.add(i);
				definedvalues.add((int)values[i]);
			}
		}
		defined = new int[positions.size()][2];
		for (int i =0; i< definedvalues.size(); i++) {
			defined[i][0] = positions.get(i);
			defined[i][1] = definedvalues.get(i);
		}
		return defined;
	}
}
