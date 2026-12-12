package cn.quiet.volume;
public final class GainTest {
    public static void main(String[] args) {
        if(Gain.db(0)!=-20 || Gain.db(110)!=0) throw new AssertionError("range");
        for(int p=10;p<=100;p++) {
            if(Math.abs(Math.pow(10,Gain.db(p)/20.0)-p/100.0)>1e-6) throw new AssertionError(p);
            if(p>10 && Gain.db(p)<=Gain.db(p-1)) throw new AssertionError("monotonic "+p);
        }
        System.out.println("91 levels OK, clamp OK");
    }
}
