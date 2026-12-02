package kademlia;

import common.DHTNode;
import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Network;
import peernet.core.Node;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.Random;

public class InitClusters implements Control {

    private static final String PAR_PROTOCOL = "protocol";
    private static final String PAR_CLUSTERS = "clusters";
    private static final String PAR_CLUSTERING = "clustering";


    public static int clusters;
    public static String clustering;
    int pid;
    Random rand;

    public  InitClusters(String prefix) {
        pid = Configuration.getPid(prefix+"."+PAR_PROTOCOL);
        clusters = Configuration.getInt(prefix+"."+PAR_CLUSTERS);
        clustering = Configuration.getString(prefix+"."+PAR_CLUSTERING);
        rand = new Random(0);
    }

    @Override
    public boolean execute() {

        int netSize = Network.size();
        System.out.println("The network size is: " + netSize);
        System.out.println("The number of clusters are: " + clusters);

        for (int i=0; i<netSize; i++) {
            Node thisNode = Network.get(i);
            Kademlia thisKademlia = (Kademlia) thisNode.getProtocol(pid);

            //random clustering
            if (clustering.equals("RANDOM")) {
                //System.out.println("Random clustering");
                thisKademlia.setClusterID(rand.nextInt(clusters));
            }
            //latency-based clustering
            else if (clustering.equals("LATENCY")) {

                //System.out.println("Latency-based clustering");

                int thisCounter = ((DHTNode) thisNode).getCounter();

                try {
                	//TODO: fix this so it does not reopen and re-read the same file for each peer!!!
                    thisKademlia.setClusterID(getNodeClusterByCounter(thisCounter));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        return false;
    }

    private int getNodeClusterByCounter(int thisCounter) throws IOException {
        //read clusters from txt file
        BufferedReader reader = new BufferedReader(new FileReader(
                "king_trace_20clusters_256intraClustDelay.txt")); // change the path accordingly
        String line = reader.readLine();
        String words[] = new String[2];

        int clusterID = 0;

        while (line != null) {
            // System.out.println(line);
            words = line.split("\\s+");
            if (Integer.parseInt(words[0]) == thisCounter) {
                clusterID = Integer.parseInt(words[1]);
                break;
            }

            line = reader.readLine();

        }

        return clusterID;
    }
}
