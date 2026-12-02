/*
 * Created on Jan 12, 2021 by Spyros Voulgaris
 *
 */
package common;

import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;

import peernet.config.Configuration;
import peernet.core.Control;
import peernet.util.IncrementalFreq;

public class Stats implements Control
{
  private static final String PAR_LOGDIR = "LOGDIR";

  public static IncrementalFreq hopsStore = new IncrementalFreq();
  public static IncrementalFreq hopsLookupSucc = new IncrementalFreq();
  public static IncrementalFreq hopsLookupFail = new IncrementalFreq();

  public static IncrementalFreq timeStore = new IncrementalFreq();
  public static IncrementalFreq timeLookupSucc = new IncrementalFreq();
  public static IncrementalFreq timeLookupFail = new IncrementalFreq();

  public static IncrementalFreq messages = new IncrementalFreq();

  private static String dir;

  public Stats(String prefix)
  {
    dir = Configuration.getString(PAR_LOGDIR);
  }



  public void save(String file, IncrementalFreq freq)
  {
    try
    {
      PrintStream out = new PrintStream(file);
      out.println("#"+freq.getAverage());

      for(int i=0; i<5000; ++i)
        out.format("%d\t%f\n", i, (100.0*freq.getFreq(i))/freq.getN());

      out.close();
    }
    catch (IOException e)
    {
      e.printStackTrace();
    }    
  }



  @Override
  public boolean execute()
  {
    int nodes = Configuration.getInt("NODES");
    int b = Configuration.getInt("B");
    int l = Configuration.getInt("L");
    int r = Configuration.getInt("R");

    String filebase = String.format("n%07d_b%02d_l%02d_r%02d", nodes, b, l, r);

    save(dir+"/hops_stor_"+filebase+".dat", hopsStore);
    save(dir+"/hops_succ_"+filebase+".dat", hopsLookupSucc);
    save(dir+"/hops_fail_"+filebase+".dat", hopsLookupFail);

    save(dir+"/time_stor_"+filebase+".dat", timeStore);
    save(dir+"/time_succ_"+filebase+".dat", timeLookupSucc);
    save(dir+"/time_fail_"+filebase+".dat", timeLookupFail);

    String line = String.format("%d\t%d\t%d\t%d", nodes, b, l, r);
    line = String.format("%s\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f",
        line,
        messages.getN() / 10000.0,  // 10000.0 is ugly => it's the number of App requests
        hopsStore.getAverage(),
        hopsLookupSucc.getAverage(),
        hopsLookupFail.getAverage(),
        timeStore.getAverage(),
        timeLookupSucc.getAverage(),
        timeLookupFail.getAverage()
        );

    PrintStream out;
    try
    {
      out = new PrintStream(new FileOutputStream("averages.dat", true));
      out.println(line);
      out.close();
    }
    catch (FileNotFoundException e)
    {
      e.printStackTrace();
    }

    return false;
  }
}
