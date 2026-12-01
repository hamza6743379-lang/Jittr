package com.hamza.macrohub

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0D0D"))
            setPadding(40, 40, 40, 40)
        }

        val title = TextView(this).apply {
            text = "AXIOM MACRO & GAME HUB"
            setTextColor(Color.parseColor("#FF1744"))
            textSize = 20f
            setPadding(0, 0, 0, 20)
        }
        rootLayout.addView(title)

        val permOverlayBtn = Button(this).apply {
            text = "1. Üstte Gösterme İzni Ver"
            setBackgroundColor(Color.parseColor("#212121"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "İzin zaten verilmiş!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        rootLayout.addView(permOverlayBtn)

        val permAccessBtn = Button(this).apply {
            text = "2. Erişilebilirlik (Makro) İzni Ver"
            setBackgroundColor(Color.parseColor("#212121"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        rootLayout.addView(permAccessBtn)

        val listTitle = TextView(this).apply {
            text = "\nOyun Seç ve Başlat (Overlay Açılır):"
            setTextColor(Color.LTGRAY)
            textSize = 15f
            setPadding(0, 16, 0, 16)
        }
        rootLayout.addView(listTitle)

        val listView = ListView(this)
        val pm = packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { pm.getApplicationLabel(it).toString() }

        val appNames = apps.map { pm.getApplicationLabel(it).toString() }
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, appNames)
        listView.adapter = adapter

        listView.setOnItemClickListener { _, _, position, _ ->
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Önce Üstte Gösterme iznini ver kanka!", Toast.LENGTH_SHORT).show()
                return@setOnItemClickListener
            }
            startService(Intent(this, OverlayService::class.java))

            val launchIntent = pm.getLaunchIntentForPackage(apps[position].packageName)
            if (launchIntent != null) {
                startActivity(launchIntent)
            }
        }

        rootLayout.addView(listView)
        setContentView(rootLayout)
    }
}
