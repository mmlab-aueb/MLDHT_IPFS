package common;

public class CountryLinkHash {
	int locationCode1;
	int locationCode2;
	int hashCode;
	
	public CountryLinkHash(int _locationCode1, int _locationCode2) {
		locationCode1 =_locationCode1;
		locationCode2 = _locationCode2;
		hashCode = this.hashCode();
	}
	
	
	@Override
	public int hashCode() {
//		String code = locationCode1+"<->"+locationCode2;
//		return code.hashCode();
		return locationCode1*100+locationCode2; //this could be faster than hashcode
	}

	@Override
	public boolean equals(Object obj) {
	    if (this.hashCode == ((CountryLinkHash)obj).hashCode())
	    	return true;
	    else
	    	return false;
	}
	
	public void setNewLocation(int _locationCode1, int _locationCode2) {
		locationCode1 =_locationCode1;
		locationCode2 = _locationCode2;
		hashCode = this.hashCode();
	}
	
	public CountryLinkHash clone() {
		return new CountryLinkHash(locationCode1, locationCode2) ;
	}
}
