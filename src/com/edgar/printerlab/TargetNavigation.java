package com.edgar.printerlab;

/** Single supervised leg at a time; never queue or automatically execute a second leg. */
final class TargetNavigation {
 static final double ARRIVED=0.10;
 static final class Step {
  final Protocol.Operation op; final double amount; final String message;
  Step(Protocol.Operation op,double amount,String message){this.op=op;this.amount=amount;this.message=message;}
 }
 static double[] parse(String[] values){
  if(values==null||values.length!=3)return null;
  double[] result=new double[3];
  for(int i=0;i<3;i++){
   if(values[i]==null||!values[i].trim().matches("[0-9]{1,3}(\\.[0-9]{1,3})?"))return null;
   result[i]=Double.parseDouble(values[i].trim());
   if(!Double.isFinite(result[i])||result[i]<0||result[i]>HomeMotionPolicy.LIMIT)return null;
  }
  return result;
 }
 static Step next(double[] current,double[] goal){
  if(current==null||current.length!=3||goal==null||goal.length!=3)return new Step(null,0,"Enter X, Y and Z from 0 to 110 mm.");
  for(int i=0;i<3;i++)if(!Double.isFinite(current[i])||current[i]<-HomeMotionPolicy.EPS||current[i]>HomeMotionPolicy.LIMIT+HomeMotionPolicy.EPS||!Double.isFinite(goal[i])||goal[i]<0||goal[i]>HomeMotionPolicy.LIMIT)return new Step(null,0,"Position or destination outside pilot limits.");
  // Raise head first if requested; otherwise X then Y, lowering last.
  int[] order=goal[2]<current[2]-ARRIVED?new int[]{2,0,1}:new int[]{0,1,2};
  Protocol.Operation[] away={Protocol.Operation.HOME_JOG_X_LEFT,Protocol.Operation.HOME_JOG_Y_FRONT,Protocol.Operation.HOME_JOG_Z_DOWN};
  Protocol.Operation[] toward={Protocol.Operation.HOME_JOG_X_RIGHT,Protocol.Operation.HOME_JOG_Y_BACK,Protocol.Operation.HOME_JOG_Z_UP};
  for(int i:order){
   double delta=goal[i]-current[i],distance=Math.abs(delta);
   if(distance<=ARRIVED)continue;
   if(distance<0.5)return new Step(null,0,"Remaining "+(i==0?"X":i==1?"Y":"Z")+" difference is under 0.5 mm; choose a different destination or re-home.");
   double max=i==2?5:10,amount=Math.min(distance,max);
   if(distance>max&&distance-max<0.5)amount=distance-0.5;
   amount=Math.min(max,Math.max(0.5,Math.round(amount*1000.0)/1000.0));
   return new Step(delta>0?away[i]:toward[i],amount,"");
  }
  return new Step(null,0,"Destination reached (within 0.1 mm reported).");
 }
}
