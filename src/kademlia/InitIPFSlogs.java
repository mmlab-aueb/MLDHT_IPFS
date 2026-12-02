package kademlia;

import common.CountryLinkHash;
import common.CustomDistribution;
import common.PeerProfile;
import common.PeerProfile.ChurnEvent;
import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Network;
import peernet.core.Node;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Scanner;
import java.util.Vector;

public class InitIPFSlogs implements Control {
	/* κog files to parse data */
	static String country_latency_filename; // = "./input_stats/logs_country_latency.dat"; TODO: make all file names variables
	static String content_popularity_filename = "./input_stats/logs_content_popularity.dat";
	static String content_popularity_by_user_filename = "./input_stats/logs_content_popularity_by_user.dat";
	static String reliability_filename = "./input_stats/logs_reliability.dat";
	static String unavailability_filename = "./input_stats/logs_unavailability.dat";
	static String reconnections_filename = "./input_stats/logs_reconnections.dat";
	static String locations_filename;// = "./input_stats/logs_locations.dat";
	
	private static final String PAR_PROTOCOL = "protocol";
	private static final String PAR_ACTIVE_NODES = "active_nodes";
	private static final String PAR_DAGLING_NODES = "dagling_nodes_ratio";
	private static final String PAR_ON_NODES = "on_nodes_ratio";
	private static final String PAR_EXP_DURATION = "exp_duration";
	private static final String PAR_REQUEST_NUM = "request_number";
	private static final String PAR_OVERWRITELATENCIES = "overwrite_latencies";
	private static final String PAR_enablechurn = "enablechurn";
	private static final String PAR_LATENCY_FILENAME = "file";
	private static final String PAR_SEED = "seed";
	private static final String PAR_CLUSTERINGPOLICY = "clusteringpolicy";
	private static final String PAR_COUNTRY_LATENCY_FILE = "country_latency_file";
	private static final String PAR_LOCATIONS_FILE = "locations_file";

	public static final int MIN_LINK_LATENCY = 10000; // 10ms
	public static final int MAX_LINK_LATENCY = 10000000; //10000ms
	private static final int NUM_OF_THREADS = 5; // 5 seams to be the sweetspot in case of very big networksizes (>5k nodes)
	private static int active_nodes;
	private static int dagling_nodes_ratio; // %
	private static int on_nodes_ratio; // %
	private static long exp_duration; // %
	private static int all_nodes; // %
	private static int request_number; // %
	private static boolean overwriteLatencies;
	private static boolean enablechurn;
	private static String clusteringpolicy;
	static int pid;
	Random rand;

	/* Data structures that store the parsed logs */
	static Map <String, Integer> country_codes = new HashMap<String, Integer>();
	static Map <Integer, Vector<Integer> > perClusterPeers = new HashMap<Integer, Vector<Integer> >();
	static Map <CountryLinkHash, Float> countries_latencys = new HashMap<>(); // key is the string representation of countries, f.i.,	CODE1_CODE2														// NEWYOURKSINDEY
	static CustomDistribution unavailabilityDistr;
	static CustomDistribution reliabilityDistr;
	static CustomDistribution contentPopularityCDFDistr;
	static CustomDistribution contentPopularityByPeerCDFDistr;
	static CustomDistribution reconnectionsDistr;
	static CustomDistribution locationsDistr;
	static Vector <Integer> workload = new Vector<Integer>();
	static PeerProfile[] peerProfiles;
	String latency_filename;
	
	public InitIPFSlogs(String prefix) {
		pid = Configuration.getPid(prefix + "." + PAR_PROTOCOL);
		active_nodes = Configuration.getInt(prefix + "." + PAR_ACTIVE_NODES);
		dagling_nodes_ratio = Configuration.getInt(prefix + "." + PAR_DAGLING_NODES);
		on_nodes_ratio = Configuration.getInt(prefix + "." + PAR_ON_NODES);
		exp_duration = Configuration.getLong(prefix + "." + PAR_EXP_DURATION);
		request_number = Configuration.getInt(prefix + "." + PAR_REQUEST_NUM);
		overwriteLatencies = Configuration.getBoolean(prefix + "." + PAR_OVERWRITELATENCIES);
		enablechurn = Configuration.getBoolean(prefix + "." + PAR_enablechurn);
		latency_filename = Configuration.getString(prefix + "." + PAR_LATENCY_FILENAME);
		clusteringpolicy = Configuration.getString(prefix + "." + PAR_CLUSTERINGPOLICY);
		country_latency_filename = Configuration.getString(prefix + "." + PAR_COUNTRY_LATENCY_FILE);
		locations_filename = Configuration.getString(prefix + "." + PAR_LOCATIONS_FILE);

		int seed = Configuration.getInt(prefix + "." + PAR_SEED);
		rand = new Random(seed);
		System.out.println(active_nodes + " " + dagling_nodes_ratio + " " + on_nodes_ratio + " ");
	}

	@Override
	public boolean execute() {

		parseCountryDistAndLatencyMatrix();
		parseChurnDistr();
		parseContentPopularityDistr();
		estimateAllNodes();
		resizeNetwork();

		generatePeerProfiles();
		assignPeerProfiles();
		generateWorkload();
		generateLinkLatencyMatrix();
		return false;
	}
	
	
	/**
	 * Sets peer cluster and peer profile
	 */
	private void assignPeerProfiles() {

	    int netSize = Network.size();

	    assert (all_nodes == netSize) : "Error #peerProfiles != netSize "+all_nodes+" != "+ netSize;
        for (int i=0; i<netSize; i++) {
        	System.out.println("assigning profile to node "+i+" profile: "+peerProfiles[i].toString());
            Node thisNode = Network.get(i);
            Kademlia thisKademlia = (Kademlia) thisNode.getProtocol(pid);
            int tmpclusterid = 0;
            if (clusteringpolicy.equals("LOCATIONBASED")){
	            //set cluster based on the country of origin
            	tmpclusterid = peerProfiles[i].getLocationCode(); // duplicate since PeerProfile contains code, 
            }else if (clusteringpolicy.equals("CHURNBASED")){
//            	 churnrate = (0,100], so we first split peers in 3 clusters 0-33,34-66,67-100 and so on.
				tmpclusterid = Math.round(peerProfiles[i].getChurnrate() % 8);
			} else {
				assert (true) : "Uknown clustering policy. Exiting.";
			}
            
			thisKademlia.setClusterID(tmpclusterid); // duplicate since PeerProfile contains code, added for backward compatibility
			thisKademlia.setPeerProfile(peerProfiles[i]);

			if (!perClusterPeers.containsKey(tmpclusterid)) {
				Vector<Integer> v = new Vector<Integer>();
				v.add(thisNode.getIndex());
				perClusterPeers.put(tmpclusterid, v);
			} else {
				perClusterPeers.get(tmpclusterid).add(thisNode.getIndex());
				}
			System.out.println("Node "+i+" ("+peerProfiles[i].getChurnrate()+") got in cluster "+tmpclusterid);
        }
	}

	// given that the overall number of nodes is not a priori known, it is configured in this function
	private void resizeNetwork() {
	    assert (Network.size() >=all_nodes): "Error, define at least "+all_nodes+" in order to conduct this experiment. Exiting";
		while (Network.size() > all_nodes) {
			Network.removeLast();
		}
		
		System.out.println("Reduced peerNet size to "+all_nodes+" nodes. Network.size(): "+Network.size());
	}

	/*
	 * Print a file that contains a NxN matrix with link latencies of all node pairs.
	 * Each column and row corresponds to a different peer; the main diagonal is 0.
	 * 
	 * Write the rows while parsing (instead of first generating a NxN matrix and then dumping it to a file) due to jvm memory constraints.
	 */
	private void generateLinkLatencyMatrix() {
		File f = new File(latency_filename);
		if (f.exists() && !overwriteLatencies) {
			System.out.println("LatencyMatrix file "+latency_filename+" exists.");
			return;
		}
		System.out.println("Going to create latency matrix "+latency_filename+" with "+Network.size()+" columns and rows.");
		String line = "";
		CountryLinkHash clh = new CountryLinkHash(0, 0);
		try {
				    
			//add ten threads
		    Vector <LatencyMatrixWritter> threads = new Vector<>();
		    int subsetsize = Network.size() / NUM_OF_THREADS;
		    System.out.println("peerProfiles.size() "+Network.size());
		    for (int i=0;i<NUM_OF_THREADS;i++) {
		    	int end = (i+1)*subsetsize-1;
		    	if (i==NUM_OF_THREADS-1) {
		    		//at last thread make sure entire matrix is added
		    		end = Network.size()-1;
		    	}
		    	LatencyMatrixWritter thr = new LatencyMatrixWritter(i, i*subsetsize, end);
		    	thr.start();
		    	threads.add(thr);
		    	System.out.println("Started thread "+i+" from: "+i*subsetsize+" until: "+ end);
		    }
		    //wait for threads to finish
		    for (int i=0;i<threads.size();i++) {
		    	threads.get(i).join();    	
		    }
		    //unify the submatrices
		 // first erase old content
			FileWriter output = new FileWriter(latency_filename, false);
		    output.write(Network.size()+"\n");
		   System.out.println("Unifying submatrices");
			for (int ff =0; ff< NUM_OF_THREADS; ff++) {
				//read submatrices	    
				FileReader input = new FileReader(latency_filename+ff);
				BufferedReader br = new BufferedReader(input);
				String tmpline;
				String content="";
		        while ((tmpline = br.readLine()) != null) {
		            content += tmpline +"\n";
		        }	
				output.write (content);
				System.out.println("Writting output of thread"+ff);
				output.flush();
			}
			output.close();
		}
		catch (Exception e) {
		      e.getStackTrace();
		    }
		System.out.println("Matrix created.");
	}
	
	/**
	 * Use many threads to split the creation of latency matrix, which can take hours in case of 10k nodes or more.
	 * Divide and conquer: Each thread creates an submatrix (subset of rows but all columns), the main thread joins the matrices at the end.
	 */
		class LatencyMatrixWritter extends Thread {
			static final int BUFFERLINESNUM=1; // turns out that writing to file line by line is faster that writing groups of files
			int startId, endId, threadId;
			PeerProfile[] _peerProfiles; // individual copies to boost performance
			HashMap <CountryLinkHash, Float>_countries_latencys;
			public LatencyMatrixWritter(int id, int start, int end) {
				 _peerProfiles = new PeerProfile[Network.size()];
				System.arraycopy(InitIPFSlogs.peerProfiles, 0, _peerProfiles, 0, Network.size());
				_countries_latencys = new<CountryLinkHash, Float> HashMap();
				 for (Entry<CountryLinkHash, Float> set :
		             InitIPFSlogs.countries_latencys.entrySet()) {
					 _countries_latencys.put(set.getKey().clone(), set.getValue());
		        }
				threadId = id;
				startId = start;
				endId = end;
			}
			
		    public void run()
		    {
		        try {
		        	// first erase old content
		        	String line;
		    		CountryLinkHash clh = new CountryLinkHash(0, 0);
		    		System.out.println("Start thread "+threadId);
					FileWriter output = new FileWriter(latency_filename+threadId, false);
				    for (int i =startId; i< Network.size() && i <= endId; i++) {
//						line = i+" "; // write the 1st column with the corresponding node id
						line = ""; // reset line contents
						for (int k=0; k<BUFFERLINESNUM;k++) {
							for (int j = 0; j< Network.size(); j++) { //j = i in order to make array symmetric and estimate only half cells thus reducing by 50% time???
								if (i == j)
									line += 0+" ";
								else {
									clh.setNewLocation(_peerProfiles[i].getLocationCode(), _peerProfiles[j].getLocationCode());
									line += (_countries_latencys.get(clh)).intValue()+" ";
								}
							}
							line += "\n";
						}
						output.write (line);
						output.flush();
					}
					output.close();
		        }
		        catch (Exception e) {
		            // Throwing an exception
		            System.out.println("Exception is caught");
		        }
		    }
		}
	

	/**
	 *  Creates a vector full of contentIds that will be sequentially requested.
	 *  The distribution of content popularity is given be the associated log file (in "parseContentPopularityDistr()")
	 */
	private void generateWorkload() {
		//estimate content IDs based on cumulative number of requests and content popularity distribution
		int[][] definedValues = contentPopularityCDFDistr.getDefinedValues();
		int ids_num = 0;
		ids_num = definedValues[0][0]*definedValues[0][1];
		for (int i=1; i<definedValues.length; i++) {
			int tmp_ids_num = definedValues[i][0] -definedValues[i-1][0]; // we do this because its a CDF distr!!
			ids_num += tmp_ids_num*definedValues[i][1];	
		}
		ids_num = request_number / ids_num;
		
		//having estimated the number of IDs, lets fill the workload vector 
		int content_id =0;
		int tmp_ids_num;
		for (int i =0; i< definedValues.length; i++ ) {
			// for each ratio of content ids add the appropriate number of replicas
			if (i>0) 
				tmp_ids_num  = definedValues[i][0] -definedValues[i-1][0]; // we do this because its a CDF distr!!
			else
				tmp_ids_num  = definedValues[i][0];
			//for the next "tmp_ids_num" content ids, add them "definedValues[i][1]" times in the workload
			for (int j=0;j<tmp_ids_num*ids_num; j++) {
				for (int k=0; k<definedValues[i][1]; k++) {
					workload.add(content_id);
				}
				content_id++;
			}
			
		}
		Collections.shuffle(workload);
		System.out.println("generateWorkload::Generated "+ids_num+"  content ids, that correspond to "+workload.size()+" requests.");
	}

	/*
	 * Estimate all_nodes based on active_nodes, on_ and dagling_nodes
	 */
	private void estimateAllNodes() {
		if (enablechurn) {
			float dagling_avg_reliability=0;
			for (int i=0;i <=100; i++) {
				dagling_avg_reliability+= reliabilityDistr.get(i);
			}
			System.out.println("active_nodes:"+active_nodes);
			System.out.println("on_nodes_ratio:"+on_nodes_ratio+"%");
			System.out.println("dagling_nodes_ratio:"+dagling_nodes_ratio+"%");
			dagling_avg_reliability = (float)dagling_avg_reliability/100;
			System.out.println("Found dagling_avg_reliability: "+dagling_avg_reliability);
			all_nodes = (int) (active_nodes *  (float)((float)on_nodes_ratio/100 + (float)(dagling_nodes_ratio /  dagling_avg_reliability)));
		}else {
			//if churn is disabled in cfg
			all_nodes = active_nodes;
		} 
		System.out.println("All nodes: "+all_nodes);
		assert (all_nodes > 0 ): "Error. network size is zero";
	}

	/**
	 * Generates the churn, location and content request profiles of the peers based
	 * on the parsed logs
	 */
	private void generatePeerProfiles() {
		int alwaysoncounter=0;
		int daglingCounter=0;
		// for each peer create a profile
		int coin;
		peerProfiles = new PeerProfile[all_nodes];
		for (int i = 0; i < all_nodes; i++) {
			PeerProfile chSession = new PeerProfile();
			System.out.println("PeerProfile No: "+i);
			// decide if its on or dangling node
			if (enablechurn)
				coin = rand.nextInt(100);
			else
				//if churn is disabled in cfg all peers are constantly on
				coin = 100;
			if (coin < dagling_nodes_ratio ) {
				/* if its dangling, generate the sessions */
				// select the reliability time
				coin = rand.nextInt(100);
				float reliability_ratio = reliabilityDistr.get(coin);
				System.out.println("reliability_ratio: " + reliability_ratio + " coin: " + coin);
				// select the number of sessions
				coin = rand.nextInt(100);
				// bias sessions: avg reliability will lead to more reconnections.
				// TODO: make bias more realistic (somehow)
				float bias = Float.min ((float) 100.0 - reliability_ratio, (float)reliability_ratio);
				coin = (int) (coin * bias/50.0);
				int session_number = (int) reconnectionsDistr.get(coin);
				System.out.println("sessions_num: " + session_number + " coin: " + coin + " bias: "+bias);
				int[] unavailabilities = new int[session_number + 1]; // add unavail at the start & end too
				int cum_unavailability = 0;
				// select the unavailability between each pair of sessions
				for (int j = 0; j < session_number + 1; j++) {
					coin = rand.nextInt(100);
					unavailabilities[j] = Math.max((int) unavailabilityDistr.get(coin),1); // it makes no sense to permit zero unavailability time
					cum_unavailability = unavailabilities[j];
					System.out.println("unavailabilities["+j+"]: " + unavailabilities[j] + " coin: " + coin
							+ " cum_unavail:" + cum_unavailability);
				}

				// make sure reliability time and unavailab_time fits the exp, otherwise shrink
				// the unavail_epochs
				if (cum_unavailability > 100.0 - reliability_ratio) {
					for (int j = 0; j < session_number + 1; j++) {
						unavailabilities[j] = Math.max((int) (unavailabilities[j] * (100.0 - reliability_ratio)/ cum_unavailability),1);
						System.out.println(
								"New normalized unavailabilities[j]: " + unavailabilities[j] + " coin: " + coin);
					}
				}
				cum_unavailability = (int) (100.0 - reliability_ratio);
				// generate sessions

				// decide start time
				System.out.println("Start time: " + unavailabilities[0]);
				
				int abs_time = unavailabilities[0];
				chSession.addChurnEventTime(exp_duration/100*abs_time, ChurnEvent.ON); //start at exp absolute time

				if (session_number == 1) {
					abs_time += reliability_ratio;
					System.out.println("End time: " + (abs_time));
					chSession.addChurnEventTime(exp_duration/100*abs_time, ChurnEvent.OFF); //stop at exp absolute time 

				}else {
					//if more than one sessions will take place					
					//TODO at the moment sessions as spit in equal fragments.. Maybe can find a more realistic approach
					for (int j = 0; j < session_number-1; j++) {
						abs_time += reliability_ratio/session_number;
						System.out.println("session stop at: "+ abs_time);
						chSession.addChurnEventTime(exp_duration/100*abs_time, ChurnEvent.OFF); 
						abs_time += unavailabilities[j+1];
						System.out.println("session start at: "+ abs_time);
						chSession.addChurnEventTime(exp_duration/100*abs_time, ChurnEvent.ON);
					}
					abs_time += reliability_ratio/session_number;
					chSession.addChurnEventTime(exp_duration/100*abs_time, ChurnEvent.OFF);

					System.out.println("End time: "+ abs_time);
					
				}
				daglingCounter++;
				chSession.setChurnrate(reliability_ratio/session_number); 
//				System.exit(1);
			}else
			{ // its an always on node
				chSession.addChurnEventTime(0L, ChurnEvent.ON); //start at exp time 0
				System.out.println("Start time: "+ 0.0);
				chSession.addChurnEventTime(exp_duration, ChurnEvent.OFF); //start at exp time 0
				System.out.println("End time: "+ 100.0);
				alwaysoncounter++;
				chSession.setChurnrate(100); // peer presents 100% availability with 1 session
			}
//			System.out.println("CummulativeUpTime: "+ chSession.getCummulativeUptime());

			//select location
			coin = rand.nextInt(100);
			int location_code = (int) Math.floor(locationsDistr.get(coin));
			System.out.println("Location code: "+ location_code+" coin:"+coin);
			chSession.setLocationCode(location_code);
			peerProfiles[i] = chSession;
			System.out.println("alwaysoncounter: "+alwaysoncounter+" daglingCounter: "+daglingCounter);
			System.out.println();
		
		}
		/*
		 * verify that churn rate creates the required number of online users at different times
		 * * verify the mean up time of users
		 * * verify the mean num of sessions (churn events)
		 */
		Long meanUpTime = 0L;
		Map<Integer, Integer> locationMap =new  HashMap<>();
		for (int i = 0; i < all_nodes; i++) {
			meanUpTime+=peerProfiles[i].getCummulativeUptime();
			int location  = peerProfiles[i].getLocationCode();
			if (locationMap.containsKey(location)) {
				locationMap.put(location, locationMap.get(location)+1);
			}else
				locationMap.put(location, 1);
		}
		for (Map.Entry<Integer, Integer> set : locationMap.entrySet()) {
			System.out.println("Verify stats: number of peers in location "+set.getKey()+" is: "+set.getValue()+ " "+(float)(set.getValue()*100/all_nodes)+"%");
		}
		System.out.println("Verify stats: churn: mean uptime of "+all_nodes+" nodes: "+(float)(meanUpTime/all_nodes*100/exp_duration)+"% of experiment");
		//check avg number of online peers at random times
		for (int kk=0;kk<10;kk++ ) {
			Long randomTime = (long)(rand.nextInt(100)*exp_duration/100);
			int numOfActivePeers=0;
			for (int i = 0; i < all_nodes; i++) {
				if(peerProfiles[i].willBeActiveAtTime(randomTime)) {
					numOfActivePeers++;
				}
			}
			System.out.println("Verify stats: churn: number of online peers at time "+randomTime+" is "+numOfActivePeers);
		}
		System.out.println("generatePeerProfiles:: Done!");
//		assert (false);
	}


	private void parseContentPopularityDistr() {
		/* parse content popularity (hardcoded) distribution */
		try {
			File myObj = new File(content_popularity_filename);
			Scanner myReader = new Scanner(myObj);
			contentPopularityCDFDistr = new CustomDistribution();
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;
				contentPopularityCDFDistr.set(Integer.parseInt(columns[0]), Float.parseFloat(columns[1]));
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}

		/* parse content popularity *by peer* (hardcoded) distribution */
		try {
			File myObj = new File(content_popularity_by_user_filename);
			Scanner myReader = new Scanner(myObj);
			contentPopularityByPeerCDFDistr = new CustomDistribution();
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;
				contentPopularityByPeerCDFDistr.set(Integer.parseInt(columns[0]), Float.parseFloat(columns[1]));
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}

	}

	/** 
	 * Reads churn distr from file @unavailability_filename
	 */
	private void parseChurnDistr() {
		/* parse unavailability (hardcoded) distribution */
		try {
			File myObj = new File(unavailability_filename);
			Scanner myReader = new Scanner(myObj);
			unavailabilityDistr = new CustomDistribution();
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;

				unavailabilityDistr.set(Integer.parseInt(columns[0]), Float.parseFloat(columns[2]));
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}
		try {
			File myObj = new File(reconnections_filename);
			reconnectionsDistr = new CustomDistribution();

			Scanner myReader = new Scanner(myObj);
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;
				reconnectionsDistr.set(Integer.parseInt(columns[0]), Float.parseFloat(columns[1]));
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}
		try {
			File myObj = new File(reliability_filename);
			Scanner myReader = new Scanner(myObj);
			reliabilityDistr = new CustomDistribution();

			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;

				reliabilityDistr.set(Integer.parseInt(columns[0]), Float.parseFloat(columns[1]));
				System.out.println(
						"Reliability: " + Integer.parseInt(columns[0]) + " -> " + Float.parseFloat(columns[1]));
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}
	}

	/*
	 * Parses the latency matrix and the peer-to-location distribution
	 */
	private void parseCountryDistAndLatencyMatrix() {
		String[] countries = null;

		try {
			File myObj = new File(country_latency_filename);
			Scanner myReader = new Scanner(myObj);
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;
				// if its the first row indicating the names of countries
				if (columns[0].startsWith("PLACES")) {
					countries = columns.clone();
					for (int i = 0; i < countries.length; i++) {
						System.out.println("Found country: " + countries[i]);
						country_codes.put(countries[i], i);
					}
					country_codes.put("OTHER", countries.length);
					continue;
				}
				// parse RTTs
				String currentCountry = columns[0];
				for (int i = 1; i < columns.length; i++) {
					System.out.println("RTT from " + currentCountry + " to " + countries[i] + " is " + columns[i]);
					int code1 = country_codes.get(currentCountry);
					int code2= country_codes.get(countries[i]);
					countries_latencys.put(new CountryLinkHash(code1, code2), Float.parseFloat(columns[i])+MIN_LINK_LATENCY); //+5 for intra-cluster latencies which are 0 by default
				}
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}
		// also parse peers to location distribution
		try {
			File myObj = new File(locations_filename);
			Scanner myReader = new Scanner(myObj);
			locationsDistr = new CustomDistribution();
			while (myReader.hasNextLine()) {
				String[] columns = getValuesInColumnsFromLine(myReader.nextLine());
				if (columns == null)
					continue;
				assert (country_codes.containsKey(columns[1])): "Εrror. Did not find country "+columns[1]+" in "+country_latency_filename+" file.";
				locationsDistr.set(Integer.parseInt(columns[0]), country_codes.get(columns[1]));
				System.out.println("Added country "+columns[1]+ " (code "+country_codes.get(columns[1])+") with ratio "+columns[0]);
			}
			myReader.close();
		} catch (FileNotFoundException e) {
			System.out.println("An error occurred.");
			e.printStackTrace();
		}
	}


	/*
	 * Returns columns of values found in line or null if line does not hold values
	 */
	String[] getValuesInColumnsFromLine(String line) {
		if (line.startsWith("#") || line.length() == 0)
			return null;
		line = line.replaceAll("\\s+", " ");
		return line.split(" ");

	}
	/**
	 * @param callerId
	 * @return -1 if no peer is found, the peer ID o
	 */
	public static int getInitializedPeerFromSameCluster(int clusterId) {
		Vector <Integer> v = perClusterPeers.get(clusterId);
		assert v != null: "Error: Did not find cluster for clusterID "+clusterId;
		int i;
		for (int k=0;k<v.size();k++) {
			i = v.get(k);
			Node thisNode = Network.get(i);
            Kademlia thisKademlia = (Kademlia) thisNode.getProtocol(pid);
			if (thisKademlia.isInitialized && thisKademlia.peerProfile.isActive())
				return i;
		}
		return -1;
	}

}
