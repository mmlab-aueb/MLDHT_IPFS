
package common;

import java.math.BigInteger;
import java.util.*;

import kademlia.Utils;
import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Network;



public class AppCacheZipf implements Control
{
    private static final String PAR_PROTOCOL = "protocol";
    private static final String PAR_BITS = "bits";
    private static final String PAR_REPS = "count";

    int pid;
    int bits;
    int value = 0;
    int count = 0;
    int reps;
    Random r;
    int counter;
    int lookupIndex;
    Integer [] lookups;

    Vector<BigInteger> validKeys = new Vector<BigInteger>();

    public AppCacheZipf(String prefix)
    {
        pid = Configuration.getPid(prefix+"."+PAR_PROTOCOL);
        bits = Configuration.getInt(prefix+"."+PAR_BITS);
        reps = Configuration.getInt(prefix+"."+PAR_REPS);
        r = new Random(0);
        counter =0;
        lookupIndex =0;

        double [] freq = new double[1400];
        double skewness = 1.2;

        for (int i=0;i<freq.length;i++) {
            freq[i] = 1 /(Math.pow((i+1),skewness));
          //  System.out.println("freq1");
          //  System.out.println(freq[i]);
        }

        for (int i=0;i<freq.length;i++) {
            freq[i] = freq[i] *(1/freq[freq.length - 1]);
           // System.out.println("freq2");

           // System.out.println(freq[i]);

        }

        int counter1 =0;

        for (int i=0;i<freq.length;i++){
            counter1 = counter1 + (int) freq[i];
        }

        lookups = new Integer[counter1];
        int counter2=0;

        for (int i=0,j=0;i<lookups.length;i++){
            lookups[i] = j;
            counter2++;
            if (counter2==(int)freq[j]){
                j++;
                counter2=0;
            }
            //System.out.println("lookups");

            //System.out.println(lookups[i]);

        }

        List<Integer> lookupsList = Arrays.asList(lookups);
        Collections.shuffle(lookupsList, r);
        lookupsList.toArray(lookups);
        System.out.println("lookups size " + lookups.length);

    }


    @Override
    public boolean execute()
    {
        int index = r.nextInt(Network.size());

        StorageProtocol prot = (StorageProtocol) Network.get(index).getProtocol(pid);

        if (counter < 1400) {
            //System.out.println(counter);

            BigInteger key;

            key = new BigInteger(bits, r);
            validKeys.add(key);

            //for (int i=0;i<1000;i++) {
            // System.out.println(Utils.pr(key));
            //}

            System.out.println("\n\nStore: " + Utils.pr(key));
            prot.store(key, value++);

            counter++;
        }
        else  {
            System.out.println("\n\nSuccessful lookup: "+ Utils.pr(validKeys.get(lookups[lookupIndex])));
            prot.lookup(validKeys.get(lookups[lookupIndex]));
            //System.out.println(counter);
            //System.out.println(counter%1000);
            counter++;
            lookupIndex++;
        }


        // If we have executed 'reps' times, return true to end experiment
        return (++count == reps);
        // return false;
    }
}

