package br.com.imagem3d

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.view.*
import android.widget.*
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity() {
    private var bitmap: Bitmap? = null
    private var mime = "image/png"
    private lateinit var preview: ModelView
    private lateinit var mode: Spinner
    private lateinit var widthBar: SeekBar; private lateinit var heightBar: SeekBar; private lateinit var depthBar: SeekBar
    private lateinit var dims: TextView
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        window.statusBarColor=Color.rgb(22,34,54); window.navigationBarColor=Color.BLACK
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(12)); setBackgroundColor(Color.rgb(246,248,252)) }
        root.addView(TextView(this).apply { text="Imagem 3D GLB"; textSize=24f; setTextColor(Color.rgb(20,42,71)); setTypeface(null,1) })
        root.addView(TextView(this).apply { text="Transforme uma imagem em um mockup 3D texturizado"; textSize=14f; setTextColor(Color.DKGRAY); setPadding(0,dp(4),0,dp(10)) })
        val pick=Button(this).apply { text="Escolher imagem PNG / JPEG"; setOnClickListener { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="image/*" },10) } }
        root.addView(pick,LinearLayout.LayoutParams(-1,dp(48)))
        preview=ModelView(this); root.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
        mode=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Caixa retangular","Painel plano")); onItemSelectedListener=object:AdapterView.OnItemSelectedListener { override fun onNothingSelected(p:AdapterView<*>?){}; override fun onItemSelected(p:AdapterView<*>?,v:View?,pos:Int,id:Long){ preview.flat=pos==1; if(pos==1)depthBar.progress=0; refresh() } } }
        root.addView(TextView(this).apply { text="Formato"; setTextColor(Color.DKGRAY) }); root.addView(mode)
        dims=TextView(this).apply { setTextColor(Color.DKGRAY); textSize=13f }; root.addView(dims)
        widthBar=slider(root,"Largura",50); heightBar=slider(root,"Altura",50); depthBar=slider(root,"Profundidade",30)
        val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply { text="⟲  Reiniciar"; setOnClickListener { preview.reset(); preview.invalidate() } },LinearLayout.LayoutParams(0,dp(48),1f))
        row.addView(Button(this).apply { text="Exportar GLB"; setOnClickListener { if(bitmap==null)toast("Escolha uma imagem primeiro") else startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="model/gltf-binary"; putExtra(Intent.EXTRA_TITLE,"meu-modelo.glb") },20) } },LinearLayout.LayoutParams(0,dp(48),1f))
        root.addView(row)
        root.addView(TextView(this).apply { text="Arraste para girar. É uma aproximação geométrica texturizada — não reconstrói lados que não aparecem na foto. Funciona offline."; textSize=12f; setTextColor(Color.GRAY); setPadding(0,dp(6),0,0) })
        setContentView(root); refresh()
    }
    private fun slider(root:LinearLayout,label:String,initial:Int):SeekBar { root.addView(TextView(this).apply { text=label; textSize=12f; setTextColor(Color.DKGRAY) }); val s=SeekBar(this).apply { max=100; progress=initial; setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(b:SeekBar?,p:Int,user:Boolean){refresh()}; override fun onStartTrackingTouch(b:SeekBar?){}; override fun onStopTrackingTouch(b:SeekBar?){} }) }; root.addView(s,LinearLayout.LayoutParams(-1,dp(28))); return s }
    private fun refresh(){ if(!::preview.isInitialized)return; val w=.5+widthBar.progress/100.0*1.5; val h=.5+heightBar.progress/100.0*1.5; val d=if(mode.selectedItemPosition==1)0.0 else .08+depthBar.progress/100.0*.92; preview.setModel(bitmap,w,h,d); dims.text=String.format(java.util.Locale("pt", "BR"),"Dimensões relativas: %.2f × %.2f × %.2f",w,h,d) }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
    @Deprecated("legacy result API") override fun onActivityResult(req:Int,res:Int,data:Intent?){super.onActivityResult(req,res,data); if(res!=RESULT_OK||data?.data==null)return; val uri=data.data!!; try { if(req==10){ val input=contentResolver.openInputStream(uri)!!; val bytes=input.use{it.readBytes()}; require(bytes.size<=30*1024*1024){"Imagem maior que 30 MB"}; mime=contentResolver.getType(uri)?:"image/png"; val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}; BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts); require(opts.outWidth>0&&opts.outHeight>0){"Arquivo de imagem inválido"}; var sample=1; while(max(opts.outWidth,opts.outHeight)/sample>2048)sample*=2; bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample; inPreferredConfig=Bitmap.Config.ARGB_8888}); preview.setModel(bitmap,bitmap.w(),bitmap.h(),bitmap.d()); refresh(); toast("Imagem carregada") } else if(req==20){ val b=bitmap?:return; val glb=GlbWriter.write(b,mime,.5+widthBar.progress/100.0*1.5,.5+heightBar.progress/100.0*1.5,if(mode.selectedItemPosition==1)0.0 else .08+depthBar.progress/100.0*.92); contentResolver.openOutputStream(uri)?.use{it.write(glb)}?:error("Não foi possível gravar"); toast("GLB exportado: ${glb.size/1024} KB") } }catch(e:Exception){toast("Erro: ${e.message?:"não foi possível processar"}")} }
    private fun Bitmap?.w()=.5+widthBar.progress/100.0*1.5; private fun Bitmap?.h()=.5+heightBar.progress/100.0*1.5; private fun Bitmap?.d()=.08+depthBar.progress/100.0*.92
}

private class ModelView(ctx: android.content.Context): View(ctx) {
    var flat=false; private var bmp:Bitmap?=null; private var w=1.0; private var h=1.0; private var d=.4; private var yaw=-.45; private var pitch=.24; private var lastX=0f; private var lastY=0f
    private val paint=Paint(3); private fun project(x:Double,y:Double,z:Double):PointF { val cy=cos(yaw);val sy=sin(yaw);val cp=cos(pitch);val sp=sin(pitch);val xx=x*cy-z*sy;val zz=x*sy+z*cy;val yy=y*cp-zz*sp;val depth=y*sp+zz*cp;val scale=min(width,height)*.66/(1.8+depth*.12);return PointF(width/2f+xx.toFloat()*scale.toFloat(),height/2f-yy.toFloat()*scale.toFloat()) }
    fun setModel(b:Bitmap?,ww:Double,hh:Double,dd:Double){bmp=b;w=ww;h=hh;d=dd;invalidate()};fun reset(){yaw=-.45;pitch=.24}
    override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(Color.rgb(232,238,247));val hw=w/2;val hh=h/2;val hd=if(flat).015 else d/2
        val corners=arrayOf(doubleArrayOf(-hw,-hh,-hd),doubleArrayOf(hw,-hh,-hd),doubleArrayOf(hw,hh,-hd),doubleArrayOf(-hw,hh,-hd),doubleArrayOf(-hw,-hh,hd),doubleArrayOf(hw,-hh,hd),doubleArrayOf(hw,hh,hd),doubleArrayOf(-hw,hh,hd))
        val faces=listOf(Triple(intArrayOf(4,5,6,7),0xffeeeeee.toInt(),true),Triple(intArrayOf(1,0,3,2),0xff777f8b.toInt(),false),Triple(intArrayOf(0,4,7,3),0xffa3abb7.toInt(),false),Triple(intArrayOf(5,1,2,6),0xffbbc3cf.toInt(),false),Triple(intArrayOf(3,7,6,2),0xff929aa6.toInt(),false),Triple(intArrayOf(0,1,5,4),0xff68717e.toInt(),false))
        val points=corners.map{project(it[0],it[1],it[2])}; for((ids,color,front) in faces){val path=Path().apply{moveTo(points[ids[0]].x,points[ids[0]].y);for(i in 1..3)lineTo(points[ids[i]].x,points[ids[i]].y);close()}; if(front&&bmp!=null){c.save();c.clipPath(path);val src=Rect(0,0,bmp!!.width,bmp!!.height);val dst=RectF(points[ids[0]].x,points[ids[0]].y,points[ids[2]].x,points[ids[2]].y);val m=Matrix();m.setPolyToPoly(floatArrayOf(0f,0f,bmp!!.width.toFloat(),0f,bmp!!.width.toFloat(),bmp!!.height.toFloat(),0f,bmp!!.height.toFloat()),0,floatArrayOf(points[ids[0]].x,points[ids[0]].y,points[ids[1]].x,points[ids[1]].y,points[ids[2]].x,points[ids[2]].y,points[ids[3]].x,points[ids[3]].y),0,4);c.drawBitmap(bmp!!,m,paint);c.restore()}else{paint.color=color;c.drawPath(path,paint)};paint.color=Color.rgb(47,58,72);paint.style=Paint.Style.STROKE;paint.strokeWidth=2f;c.drawPath(path,paint);paint.style=Paint.Style.FILL }
        if(bmp==null){paint.color=Color.DKGRAY;paint.textSize=dp(14).toFloat();c.drawText("Sua prévia aparecerá aqui",dp(12).toFloat(),height-dp(18).toFloat(),paint)}
    }
    override fun onTouchEvent(e:android.view.MotionEvent):Boolean{when(e.action){MotionEvent.ACTION_DOWN->{lastX=e.x;lastY=e.y;return true};MotionEvent.ACTION_MOVE->{yaw+=(e.x-lastX)*.012;pitch=((pitch+(e.y-lastY)*.008).coerceIn(-1.1,1.1));lastX=e.x;lastY=e.y;invalidate();return true}};return true}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}

private object GlbWriter {
    fun write(bitmap:Bitmap,mime:String,w:Double,h:Double,d:Double):ByteArray {
        require(w>0&&h>0&&d>=0)
        val image=ByteArrayOutputStream().also{bitmap.compress(if(mime.contains("jpeg"))Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG,92,it)}.toByteArray()
        val pos=ArrayList<Float>();val nor=ArrayList<Float>();val uv=ArrayList<Float>();val idx=ArrayList<Int>()
        fun face(v:Array<DoubleArray>,n:DoubleArray){val base=pos.size/3;for(i in 0..3){pos.add(v[i][0].toFloat());pos.add(v[i][1].toFloat());pos.add(v[i][2].toFloat());repeat(3){nor.add(n[it].toFloat())}};uv.addAll(listOf(0f,1f,1f,1f,1f,0f,0f,0f));idx.addAll(listOf(base,base+1,base+2,base,base+2,base+3))}
        val x=w/2;val y=h/2;val z=max(d/2,.005)
        face(arrayOf(doubleArrayOf(-x,-y,z),doubleArrayOf(x,-y,z),doubleArrayOf(x,y,z),doubleArrayOf(-x,y,z)),doubleArrayOf(0.0,0.0,1.0))
        face(arrayOf(doubleArrayOf(x,-y,-z),doubleArrayOf(-x,-y,-z),doubleArrayOf(-x,y,-z),doubleArrayOf(x,y,-z)),doubleArrayOf(0.0,0.0,-1.0))
        face(arrayOf(doubleArrayOf(-x,-y,-z),doubleArrayOf(-x,-y,z),doubleArrayOf(-x,y,z),doubleArrayOf(-x,y,-z)),doubleArrayOf(-1.0,0.0,0.0))
        face(arrayOf(doubleArrayOf(x,-y,z),doubleArrayOf(x,-y,-z),doubleArrayOf(x,y,-z),doubleArrayOf(x,y,z)),doubleArrayOf(1.0,0.0,0.0))
        face(arrayOf(doubleArrayOf(-x,y,z),doubleArrayOf(x,y,z),doubleArrayOf(x,y,-z),doubleArrayOf(-x,y,-z)),doubleArrayOf(0.0,1.0,0.0))
        face(arrayOf(doubleArrayOf(-x,-y,-z),doubleArrayOf(x,-y,-z),doubleArrayOf(x,-y,z),doubleArrayOf(-x,-y,z)),doubleArrayOf(0.0,-1.0,0.0))
        val p=packFloats(pos);val n=packFloats(nor);val t=packFloats(uv);val ib=ByteBuffer.allocate(idx.size*2).order(ByteOrder.LITTLE_ENDIAN).apply{idx.forEach{putShort(it.toShort())}}.array()
        val blob=ByteArrayOutputStream();fun append(b:ByteArray):Int{while(blob.size()%4!=0)blob.write(0);val off=blob.size();blob.write(b);return off}
        val po=append(p);val no=append(n);val uo=append(t);val io=append(ib);val to=append(image)
        val mimeType=if(mime.contains("jpeg"))"image/jpeg" else "image/png"
        val json="""{"asset":{"version":"2.0","generator":"Imagem 3D GLB"},"scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0}],"meshes":[{"primitives":[{"attributes":{"POSITION":0,"NORMAL":1,"TEXCOORD_0":2},"indices":3,"material":0}]}],"materials":[{"pbrMetallicRoughness":{"baseColorTexture":{"index":0},"metallicFactor":0.0,"roughnessFactor":0.82},"alphaMode":"BLEND","doubleSided":true}],"textures":[{"source":0}],"images":[{"bufferView":4,"mimeType":"$mimeType"}],"accessors":[{"bufferView":0,"componentType":5126,"count":24,"type":"VEC3","min":[${-x},${-y},${-z}],"max":[${x},${y},${z}]},{"bufferView":1,"componentType":5126,"count":24,"type":"VEC3"},{"bufferView":2,"componentType":5126,"count":24,"type":"VEC2"},{"bufferView":3,"componentType":5123,"count":36,"type":"SCALAR"}],"bufferViews":[{"buffer":0,"byteOffset":$po,"byteLength":${p.size},"target":34962},{"buffer":0,"byteOffset":$no,"byteLength":${n.size},"target":34962},{"buffer":0,"byteOffset":$uo,"byteLength":${t.size},"target":34962},{"buffer":0,"byteOffset":$io,"byteLength":${ib.size},"target":34963},{"buffer":0,"byteOffset":$to,"byteLength":${image.size}}],"buffers":[{"byteLength":${blob.size()}}]}"""
        val jsonBytes=json.toByteArray(Charsets.UTF_8);val jp=((jsonBytes.size+3)/4)*4;val bin=blob.toByteArray();val bp=((bin.size+3)/4)*4;val total=12+8+jp+8+bp
        return ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN).apply{putInt(0x46546c67);putInt(2);putInt(total);putInt(jp);putInt(0x4e4f534a);put(jsonBytes);repeat(jp-jsonBytes.size){put(0x20)};putInt(bp);putInt(0x004e4942);put(bin);repeat(bp-bin.size){put(0)}}.array()
    }
    private fun packFloats(a:List<Float>)=ByteBuffer.allocate(a.size*4).order(ByteOrder.LITTLE_ENDIAN).apply{a.forEach{putFloat(it)}}.array()
}
