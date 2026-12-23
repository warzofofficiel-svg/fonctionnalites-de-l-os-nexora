// Fond vivant : des plis de verre calculés en WebGL, qui réagissent au doigt, au déverrouillage et à la voix.
const WALL={e:0,te:0,p:9,px:.5,py:.5,mx:0,tx:0,off:false};
{const c=document.createElement('canvas'),gl=c.getContext('webgl',{antialias:false,alpha:false,powerPreference:'low-power'});c.id='live';
WALL.pulse=(x=.5,y=.5)=>{WALL.p=0;WALL.px=x;WALL.py=y};
if(gl){const V='attribute vec2 a;void main(){gl_Position=vec4(a,0.,1.);}',F=`precision highp float;uniform vec2 R,P;uniform float T,E,W,M;uniform vec3 A,B,D;
float H(vec2 p){float t=T*.09;p+=vec2(M*.12,0.);for(int i=0;i<3;i++){float k=float(i);p+=.52*sin(p.yx*vec2(1.25,1.6)+vec2(t+k*1.7,-t*1.3+k*2.1));}return sin(p.x*1.9+p.y*1.25+t*2.)+.35*sin(p.y*2.6-p.x*1.1-t*3.);}
void main(){vec2 u=gl_FragCoord.xy/R,p=(gl_FragCoord.xy-.5*R)/R.x*2.1;float d=distance(gl_FragCoord.xy,P*R)/R.x;float w=exp(-pow((d-W*1.5)*4.5,2.))*exp(-W*1.7);p+=w*.28*normalize(gl_FragCoord.xy-P*R+.01);
p*=1.-E*.12*sin(T*2.4);float e=.012,h=H(p);vec3 n=normalize(vec3(h-H(p+vec2(e,0.)),h-H(p+vec2(0.,e)),e*1.15));
vec3 L=normalize(vec3(-.55,.75,.55));float df=max(dot(n,L),0.),sp=pow(max(dot(n,normalize(L+vec3(0.,0.,1.))),0.),46.),fr=pow(1.-n.z,2.2),s2=pow(max(dot(n,normalize(vec3(.8,-.35,.45))),0.),7.);
vec3 c=D*.10+D*df*.55+A*pow(df,2.4)*.75+A*s2*.42+B*fr*df*.42+mix(B,vec3(1.),.55)*sp*.85;c*=.62+.38*smoothstep(-1.2,1.,h);
c+=A*E*(.18+.25*fr)+B*w*.75;c*=1.-.5*smoothstep(.55,1.05,distance(u,vec2(.62,.6)));c*=mix(.45,1.,smoothstep(0.,.42,u.y));
c+=(fract(sin(dot(gl_FragCoord.xy,vec2(12.9,78.2)))*43758.5)-.5)/170.;gl_FragColor=vec4(c,1.);}`;
const sh=(t,s)=>{const o=gl.createShader(t);gl.shaderSource(o,s);gl.compileShader(o);if(!gl.getShaderParameter(o,gl.COMPILE_STATUS))console.error(gl.getShaderInfoLog(o));return o},P=gl.createProgram();gl.attachShader(P,sh(gl.VERTEX_SHADER,V));gl.attachShader(P,sh(gl.FRAGMENT_SHADER,F));gl.linkProgram(P);gl.useProgram(P);gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),gl.STATIC_DRAW);gl.enableVertexAttribArray(0);gl.bindAttribLocation(P,0,'a');gl.vertexAttribPointer(gl.getAttribLocation(P,'a'),2,gl.FLOAT,false,0,0);
const U={};['R','P','T','E','W','M','A','B','D'].forEach(k=>U[k]=gl.getUniformLocation(P,k));const hex=k=>{const v=getComputedStyle(document.documentElement).getPropertyValue(k).trim();return [1,3,5].map(i=>parseInt(v.slice(i,i+2),16)/255)};
let last=0,t=40,pal,key;const size=()=>{const r=$('#wall'),s=.62;c.width=Math.max(2,r.clientWidth*s);c.height=Math.max(2,r.clientHeight*s);gl.viewport(0,0,c.width,c.height)};
const draw=()=>{if(key!=theme){key=theme;pal=[hex('--a'),hex('--a2'),hex('--deep')]}gl.uniform2f(U.R,c.width,c.height);gl.uniform2f(U.P,WALL.px,1-WALL.py);gl.uniform1f(U.T,t);gl.uniform1f(U.E,WALL.e);gl.uniform1f(U.W,WALL.p);gl.uniform1f(U.M,WALL.mx);gl.uniform3fv(U.A,pal[0]);gl.uniform3fv(U.B,pal[1]);gl.uniform3fv(U.D,pal[2]);gl.drawArrays(gl.TRIANGLES,0,3)};
// 30 images par seconde, et rien du tout quand une app couvre le fond
const loop=n=>{requestAnimationFrame(loop);if(n-last<32)return;const d=Math.min(.1,(n-last)/1000);last=n;if(document.hidden||WALL.off&&!WALL.once)return;WALL.once=0;if((RM||mode=='eco')&&key==theme)return;t+=d*(1+WALL.e*5);WALL.p+=d*1.1;WALL.e+=(WALL.te-WALL.e)*Math.min(1,d*4);WALL.mx+=(WALL.tx-WALL.mx)*Math.min(1,d*5);draw()};
WALL.start=()=>{$('#wall').replaceChildren(c);size();new ResizeObserver(()=>{size();draw()}).observe($('#wall'));requestAnimationFrame(loop)}}
else WALL.start=()=>{};}
