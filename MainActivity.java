package com.nova.vector;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {

    private EditorView editor;
    private LinearLayout root, toolbar;
    private TextView status;
    private int activeColor = Color.rgb(86,150,255);
    private static final int REQ_EXPORT = 41;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        getWindow().setStatusBarColor(Color.rgb(17,20,28));
        getWindow().setNavigationBarColor(Color.rgb(17,20,28));

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(22,26,35));

        TextView brand = new TextView(this);
        brand.setText("NOVA VECTOR • Published by Samarth Chougule");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(15);
        brand.setPadding(14,14,8,14);
        brand.setBackgroundColor(Color.rgb(17,20,28));
        root.addView(brand);

        HorizontalScrollView sc = new HorizontalScrollView(this);
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setPadding(5,5,5,5);
        sc.addView(toolbar);
        root.addView(sc);

        editor = new EditorView(this);
        root.addView(editor,
            new LinearLayout.LayoutParams(-1,0,1));

        status = new TextView(this);
        status.setText("Select a tool, then draw on the artboard.");
        status.setTextColor(Color.LTGRAY);
        status.setPadding(10,8,10,8);
        root.addView(status);

        setContentView(root);
        buildToolbar();
    }

    private void addTool(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(
                Color.rgb(48,57,73)));

        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-2,-2);

        p.setMargins(3,2,3,2);
        toolbar.addView(b,p);
        b.setOnClickListener(v -> action.run());
    }

    private void buildToolbar() {
        addTool("Select",()->editor.setTool(EditorView.Tool.SELECT));
        addTool("Rectangle",()->editor.setTool(EditorView.Tool.RECT));
        addTool("Ellipse",()->editor.setTool(EditorView.Tool.ELLIPSE));
        addTool("Line",()->editor.setTool(EditorView.Tool.LINE));
        addTool("Freehand",()->editor.setTool(EditorView.Tool.PENCIL));
        addTool("Text",()->editor.addText());
        addTool("Color",()->chooseColor());
        addTool("Undo",()->editor.undo());
        addTool("Redo",()->editor.redo());
        addTool("Delete",()->editor.deleteSelected());
        addTool("Layers",()->showLayers());
        addTool("Save",()->saveProject());
        addTool("Export PNG",()->exportPng());
        addTool("Clear",()->editor.clear());
    }

    private void chooseColor() {
        final String[] colors = {
            "Blue","Red","Yellow","Green",
            "White","Black","Purple"
        };

        final int[] values = {
            Color.rgb(86,150,255),
            Color.RED,
            Color.YELLOW,
            Color.GREEN,
            Color.WHITE,
            Color.BLACK,
            Color.MAGENTA
        };

        new AlertDialog.Builder(this)
            .setTitle("Object color")
            .setItems(colors,(d,w)->{
                activeColor = values[w];
                editor.setColor(activeColor);
            })
            .show();
    }

    private void showLayers() {
        String[] names = editor.layerNames();

        new AlertDialog.Builder(this)
            .setTitle("Layers / Objects")
            .setItems(names,(d,w)->{
                editor.select(w);
            })
            .setPositiveButton("Add layer",(d,w)->{
                editor.addLayer();
            })
            .setNegativeButton("Close",null)
            .show();
    }

    private void saveProject() {
        try {
            String data = editor.serialize();

            File f = new File(
                getExternalFilesDir(null),
                "nova-vector-project.json"
            );

            try(FileOutputStream o = new FileOutputStream(f)) {
                o.write(data.getBytes("UTF-8"));
            }

            status.setText("Project saved: "+f.getName());

            Toast.makeText(this,
                "Project saved to app storage",
                Toast.LENGTH_SHORT).show();

        } catch(Exception e) {
            status.setText("Save failed: "+e.getMessage());
        }
    }

    private void exportPng() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/png");
        i.putExtra(Intent.EXTRA_TITLE,"nova-vector-artwork.png");
        startActivityForResult(i,REQ_EXPORT);
    }

    @Override
    protected void onActivityResult(int req,int res,Intent data) {
        super.onActivityResult(req,res,data);

        if(req==REQ_EXPORT && res==RESULT_OK && data!=null) {
            try(OutputStream out =
                getContentResolver().openOutputStream(data.getData())) {

                Bitmap b = editor.renderBitmap(1800,1200);
                b.compress(Bitmap.CompressFormat.PNG,100,out);
                status.setText("PNG exported successfully.");

            } catch(Exception e) {
                status.setText("Export failed: "+e.getMessage());
            }
        }
    }

    class EditorView extends View {

        enum Tool {
            SELECT, RECT, ELLIPSE, LINE, PENCIL
        }

        class Obj {
            int type,color;
            float x,y,w,h;
            String text;
            ArrayList<float[]> points = new ArrayList<>();
            boolean visible = true;
            int layer;
        }

        ArrayList<Obj> objects = new ArrayList<>();

        // Corrected Undo/Redo history declarations
        ArrayList<ArrayList<Obj>> undo = new ArrayList<>();
        ArrayList<ArrayList<Obj>> redo = new ArrayList<>();

        Tool tool = Tool.SELECT;

        int color = Color.rgb(86,150,255);
        int selected = -1;
        int layers = 1;

        float sx,sy,lx,ly;
        Obj drawing;

        android.graphics.Paint paint =
            new android.graphics.Paint(3);

        EditorView(Context c) {
            super(c);
            setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        }

        void setTool(Tool t) {
            tool = t;
            status.setText("Tool: "+t.name());
        }

        void setColor(int c) {
            color = c;

            if(selected>=0 && selected<objects.size()) {
                snapshot();
                objects.get(selected).color = c;
            }

            invalidate();
        }

        void snapshot() {
            undo.add(cloneObjects());

            if(undo.size()>30) {
                undo.remove(0);
            }

            redo.clear();
        }

        ArrayList<Obj> cloneObjects() {
            ArrayList<Obj> a = new ArrayList<>();

            for(Obj o:objects) {
                Obj n = new Obj();

                n.type=o.type;
                n.color=o.color;
                n.x=o.x;
                n.y=o.y;
                n.w=o.w;
                n.h=o.h;
                n.text=o.text;
                n.layer=o.layer;

                for(float[] p:o.points) {
                    n.points.add(p.clone());
                }

                a.add(n);
            }

            return a;
        }

        void restore(ArrayList<Obj> a) {
            objects.clear();
            objects.addAll(a);
            selected=-1;
            invalidate();
        }

        void undo() {
            if(!undo.isEmpty()) {
                redo.add(cloneObjects());
                restore(undo.remove(undo.size()-1));
            }
        }

        void redo() {
            if(!redo.isEmpty()) {
                undo.add(cloneObjects());
                restore(redo.remove(redo.size()-1));
            }
        }

        void deleteSelected() {
            if(selected>=0 && selected<objects.size()) {
                snapshot();
                objects.remove(selected);
                selected=-1;
                invalidate();
            }
        }

        void clear() {
            snapshot();
            objects.clear();
            selected=-1;
            invalidate();
        }

        void addLayer() {
            layers++;
            status.setText("Layer "+layers+" created.");
        }

        String[] layerNames() {
            String[] s = new String[objects.size()];

            for(int i=0;i<s.length;i++) {
                s[i]="Object "+(i+1)+
                    (i==selected?" • selected":"");
            }

            return s.length==0
                ? new String[]{"No objects yet"}:s;
        }

        void select(int i) {
            if(i<objects.size()) {
                selected=i;
                invalidate();
            }
        }

        void addText() {
            snapshot();

            Obj o = new Obj();
            o.type=5;
            o.color=color;
            o.x=getWidth()/2f;
            o.y=getHeight()/2f;
            o.text="NOVA VECTOR";
            o.layer=layers-1;

            objects.add(o);
            selected=objects.size()-1;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);

            c.drawColor(Color.rgb(34,39,50));

            float pad=26;

            c.save();
            c.translate(pad,pad);

            float aw=getWidth()-pad*2;
            float ah=getHeight()-pad*2;

            paint.setColor(Color.WHITE);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            c.drawRect(0,0,aw,ah,paint);

            paint.setColor(0xFFE3E7ED);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(1);

            for(int x=0;x<aw;x+=40) {
                c.drawLine(x,0,x,ah,paint);
            }

            for(int y=0;y<ah;y+=40) {
                c.drawLine(0,y,aw,y,paint);
            }

            for(int i=0;i<objects.size();i++) {
                Obj o=objects.get(i);

                if(!o.visible) continue;

                paint.setColor(o.color);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setStrokeWidth(Math.max(2,o.h));

                switch(o.type) {

                    case 1:
                        c.drawRect(o.x,o.y,o.x+o.w,o.y+o.h,paint);
                        break;

                    case 2:
                        c.drawOval(o.x,o.y,o.x+o.w,o.y+o.h,paint);
                        break;

                    case 3:
                        paint.setStyle(android.graphics.Paint.Style.STROKE);
                        c.drawLine(o.x,o.y,o.x+o.w,o.y+o.h,paint);
                        break;

                    case 4:
                        paint.setStyle(android.graphics.Paint.Style.STROKE);
                        paint.setStrokeWidth(5);

                        for(int j=1;j<o.points.size();j++) {
                            float[] a=o.points.get(j-1);
                            float[] b=o.points.get(j);
                            c.drawLine(a[0],a[1],b[0],b[1],paint);
                        }
                        break;

                    case 5:
                        paint.setTextSize(38);
                        c.drawText(o.text,o.x,o.y,paint);
                        break;
                }
            }

            if(selected>=0 && selected<objects.size()) {
                Obj o=objects.get(selected);

                paint.setColor(Color.rgb(30,120,255));
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(2);

                c.drawRect(
                    o.x-5,o.y-5,
                    o.x+Math.max(12,o.w)+5,
                    o.y+Math.max(12,o.h)+5,
                    paint
                );
            }

            c.restore();
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            float x=e.getX()-26;
            float y=e.getY()-26;

            if(e.getAction()==0) {
                sx=x;
                sy=y;
                lx=x;
                ly=y;

                if(tool==Tool.SELECT) {
                    selected=-1;

                    for(int i=objects.size()-1;i>=0;i--) {
                        Obj o=objects.get(i);

                        if(x>=o.x-8 &&
                           x<=o.x+Math.max(18,o.w)+8 &&
                           y>=o.y-45 &&
                           y<=o.y+Math.max(18,o.h)+8) {
                            selected=i;
                            break;
                        }
                    }

                    if(selected>=0) snapshot();

                } else {
                    snapshot();

                    drawing=new Obj();
                    drawing.color=color;
                    drawing.x=x;
                    drawing.y=y;
                    drawing.layer=layers-1;

                    if(tool==Tool.RECT) drawing.type=1;
                    else if(tool==Tool.ELLIPSE) drawing.type=2;
                    else if(tool==Tool.LINE) drawing.type=3;
                    else drawing.type=4;

                    drawing.points.add(new float[]{x,y});
                    objects.add(drawing);
                    selected=objects.size()-1;
                }

                invalidate();
                return true;

            } else if(e.getAction()==1 || e.getAction()==2) {

                if(tool==Tool.SELECT && selected>=0) {
                    Obj o=objects.get(selected);
                    o.x+=x-lx;
                    o.y+=y-ly;

                } else if(drawing!=null) {
                    drawing.w=x-sx;
                    drawing.h=y-sy;

                    if(drawing.type==4) {
                        drawing.points.add(new float[]{x,y});
                    }
                }

                lx=x;
                ly=y;
                invalidate();

                if(e.getAction()==1) drawing=null;

                return true;
            }

            return true;
        }

        Bitmap renderBitmap(int w,int h) {
            Bitmap b=Bitmap.createBitmap(
                w,h,Bitmap.Config.ARGB_8888
            );

            Canvas c=new Canvas(b);

            float scale=Math.min(
                (w-52f)/Math.max(1,getWidth()-52),
                (h-52f)/Math.max(1,getHeight()-52)
            );

            c.save();
            c.scale(scale,scale);
            draw(c);
            c.restore();

            return b;
        }

        String serialize() {
            StringBuilder s=new StringBuilder(
                "{\"app\":\"NOVA VECTOR\","
                +"\"publisher\":\"Samarth Chougule\","
                +"\"objects\":["
            );

            for(int i=0;i<objects.size();i++) {
                Obj o=objects.get(i);

                if(i>0) s.append(',');

                s.append("{\"type\":").append(o.type)
                 .append(",\"x\":").append(o.x)
                 .append(",\"y\":").append(o.y)
                 .append(",\"w\":").append(o.w)
                 .append(",\"h\":").append(o.h)
                 .append(",\"color\":").append(o.color)
                 .append("}");
            }

            return s.append("]}").toString();
        }
    }
    }
