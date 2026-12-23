package os.nexora

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import kotlinx.coroutines.*

private const val FOLDS = """
uniform float2 R; uniform float T; uniform float E; uniform float M;
float H(float2 p){float t=T*.09;p.x+=M*.12;for(int i=0;i<3;i++){float k=float(i);p+=.52*sin(p.yx*float2(1.25,1.6)+float2(t+k*1.7,-t*1.3+k*2.1));}return sin(p.x*1.9+p.y*1.25+t*2.)+.35*sin(p.y*2.6-p.x*1.1-t*3.);}
half4 main(float2 f){f.y=R.y-f.y;float2 u=f/R;float2 p=(f-.5*R)/R.x*2.1;p*=1.-E*.12*sin(T*2.4);float e=.012;float h=H(p);
float3 n=normalize(float3(h-H(p+float2(e,0.)),h-H(p+float2(0.,e)),e*1.15));float3 L=normalize(float3(-.55,.75,.55));
float df=max(dot(n,L),0.);float sp=pow(max(dot(n,normalize(L+float3(0.,0.,1.))),0.),46.);float fr=pow(1.-n.z,2.2);float s2=pow(max(dot(n,normalize(float3(.8,-.35,.45))),0.),7.);
float3 A=float3(.122,.357,1.);float3 B=float3(.435,.72,1.);float3 D=float3(.016,.06,.26);
float3 c=D*.10+D*df*.55+A*pow(df,2.4)*.75+A*s2*.42+B*fr*df*.42+mix(B,float3(1.),.55)*sp*.85;c*=.62+.38*smoothstep(-1.2,1.,h);c+=A*E*(.18+.25*fr);
c*=1.-.5*smoothstep(.55,1.05,distance(u,float2(.62,.6)));c*=mix(.45,1.,smoothstep(0.,.42,u.y));c+=(fract(sin(dot(f,float2(12.9,78.2)))*43758.5)-.5)/170.;return half4(half3(clamp(c,0.,1.)),1.);}"""

/** Fond vivant : des plis de verre calculés sur la puce graphique. 30 images/s, à l'arrêt dès que l'écran est caché. */
@Composable fun LivingWallpaper(energy: () -> Float, shift: () -> Float, running: Boolean, modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT >= 33) Folds(energy, shift, running, modifier)
    else Box(modifier.fillMaxSize().background(Nx.Black).background(Brush.radialGradient(listOf(Nx.Electric, Nx.Night, Color.Transparent), Offset(1000f, 1100f), 1400f)))
}
@RequiresApi(33) @Composable private fun Folds(energy: () -> Float, shift: () -> Float, running: Boolean, modifier: Modifier) {
    val shader = remember { RuntimeShader(FOLDS) }; val brush = remember { ShaderBrush(shader) }
    var time by remember { mutableFloatStateOf(40f) }; val life = LocalLifecycleOwner.current
    LaunchedEffect(running) { if (running) life.repeatOnLifecycle(Lifecycle.State.RESUMED) { while (true) { delay(33); time += .033f * (1 + energy() * 5) } } }
    Spacer(modifier.fillMaxSize().drawBehind { shader.setFloatUniform("R", size.width, size.height); shader.setFloatUniform("T", time); shader.setFloatUniform("E", energy()); shader.setFloatUniform("M", shift()); drawRect(brush) })
}
