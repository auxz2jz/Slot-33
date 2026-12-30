package com.edgar.printerlab;
/** UI selections are independent. Actual commands still pass all motion policies. */
final class JogSteps {
 static double[] options(boolean z){return z?new double[]{0.5,1,5}:new double[]{0.5,1,5,10};}
 static double restore(double amount,boolean z){for(double n:options(z))if(n==amount)return n;return z?5:10;}
 static double restoreXY(double amount){return restore(amount,false);}
 static double restoreZ(double amount){return restore(amount,true);}
}
