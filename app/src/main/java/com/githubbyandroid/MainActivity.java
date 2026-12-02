package com.githubbyandroid;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import android.graphics.Typeface;
import android.content.ContentResolver;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.util.Base64;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_FOLDER = 41;
    private EditText owner, repo, branch, token, message;
    private TextView folderLabel, status;
    private Uri folderUri;
    private Button uploadButton;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(20, 24, 20, 24);
        page.setBackgroundColor(0xFFF4F5F7);
        scroll.addView(page);

        TextView title = new TextView(this);
        title.setText("GitHub By Android");
        title.setTextSize(25);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF20252B);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("انتقال پوشه پروژه اندروید به مخزن GitHub");
        subtitle.setTextSize(15);
        subtitle.setTextColor(0xFF59636E);
        subtitle.setPadding(0, 8, 0, 18);
        page.addView(subtitle);

        owner = field(page, "نام کاربری GitHub");
        repo = field(page, "نام مخزن (Repository)");
        branch = field(page, "شاخه مقصد (Branch)");
        branch.setText("main");
        token = field(page, "توکن دسترسی GitHub (Personal Access Token)");
        token.setInputType(129);
        message = field(page, "پیام Commit");
        message.setText("Upload project from GitHub By Android");

        Button choose = button("انتخاب پوشه پروژه");
        page.addView(choose);
        folderLabel = new TextView(this);
        folderLabel.setText("هنوز پوشه‌ای انتخاب نشده است");
        folderLabel.setTextSize(13);
        folderLabel.setPadding(4, 10, 4, 16);
        page.addView(folderLabel);
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, PICK_FOLDER);
        });

        uploadButton = button("انتقال پروژه به GitHub");
        uploadButton.setBackgroundColor(0xFF247A45);
        page.addView(uploadButton);
        uploadButton.setOnClickListener(v -> startUpload());

        status = new TextView(this);
        status.setText("وضعیت: آماده");
        status.setTextSize(14);
        status.setTextColor(0xFF20252B);
        status.setPadding(4, 18, 4, 8);
        page.addView(status);

        TextView note = new TextView(this);
        note.setText("نکته: برای ارتباط با GitHub باید یک توکن با دسترسی Contents: Read and write وارد کنید. توکن فقط برای درخواست‌های همین اجرا استفاده می‌شود و در برنامه ذخیره نمی‌شود.");
        note.setTextSize(12);
        note.setTextColor(0xFF6A737D);
        note.setPadding(4, 16, 4, 8);
        page.addView(note);
        setContentView(scroll);
    }

    private EditText field(LinearLayout parent, String hint) {
        TextView label = new TextView(this);
        label.setText(hint);
        label.setTextSize(13);
        label.setTextColor(0xFF303943);
        label.setPadding(2, 12, 2, 5);
        parent.addView(label);
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setPadding(12, 8, 12, 8);
        e.setBackgroundColor(0xFFFFFFFF);
        parent.addView(e, new LinearLayout.LayoutParams(-1, 50));
        return e;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        return b;
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FOLDER && resultCode == RESULT_OK && data != null) {
            folderUri = data.getData();
            getContentResolver().takePersistableUriPermission(folderUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            folderLabel.setText("پوشه انتخاب شد: " + folderUri.getLastPathSegment());
        }
    }

    private void startUpload() {
        String u = owner.getText().toString().trim();
        String r = repo.getText().toString().trim();
        String b = branch.getText().toString().trim();
        String t = token.getText().toString().trim();
        if (u.isEmpty() || r.isEmpty() || b.isEmpty() || t.isEmpty() || folderUri == null) {
            status.setText("لطفاً تمام اطلاعات و پوشه پروژه را مشخص کنید.");
            return;
        }
        uploadButton.setEnabled(false);
        status.setText("در حال آماده‌سازی فایل‌ها...");
        final String commitMessage = message.getText().toString().trim().isEmpty()
                ? "Upload project from Android" : message.getText().toString().trim();
        worker.execute(() -> {
            try {
                List<ProjectFile> projectFiles = new ArrayList<>();
                collect(folderUri, "", projectFiles);
                if (projectFiles.isEmpty()) throw new Exception("پوشه انتخاب‌شده فایل قابل انتقال ندارد.");
                postStatus("تعداد فایل‌های پیدا شده: " + projectFiles.size() + "؛ در حال ارسال...");
                uploadTree(u, r, b, t, commitMessage, projectFiles);
                postStatus("انتقال با موفقیت انجام شد. تعداد فایل‌ها: " + projectFiles.size());
            } catch (Exception ex) {
                postStatus("انتقال انجام نشد: " + safeMessage(ex));
            } finally {
                runOnUiThread(() -> uploadButton.setEnabled(true));
            }
        });
    }

    private String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }
    private void postStatus(String s) { runOnUiThread(() -> status.setText(s)); }

    private static class ProjectFile {
        String path; byte[] data;
        ProjectFile(String p, byte[] d) { path = p; data = d; }
    }

    private void collect(Uri tree, String relative, List<ProjectFile> out) throws Exception {
        Uri children = childUri(tree, relative);
        android.database.Cursor c = getContentResolver().query(children,
                new String[]{"document_id", "mime_type", "_display_name"}, null, null, null);
        if (c == null) return;
        try {
            while (c.moveToNext()) {
                String id = c.getString(0), mime = c.getString(1), name = c.getString(2);
                String path = relative.isEmpty() ? name : relative + "/" + name;
                Uri doc = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id);
                if ("vnd.android.document/directory".equals(mime)) {
                    collect(tree, path, out);
                } else {
                    if (skipFile(path)) continue;
                    try (InputStream in = getContentResolver().openInputStream(doc);
                         ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                        if (in == null) continue;
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) > 0) bytes.write(buf, 0, n);
                        out.add(new ProjectFile(path, bytes.toByteArray()));
                    }
                }
            }
        } finally { c.close(); }
    }

    private Uri childUri(Uri tree, String relative) throws Exception {
        String rootId = android.provider.DocumentsContract.getTreeDocumentId(tree);
        String docId = rootId;
        if (!relative.isEmpty()) {
            String[] parts = relative.split("/");
            for (String part : parts) docId = docId + "/" + part;
        }
        Uri parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, docId);
        return android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
    }

    private boolean skipFile(String path) {
        String p = "/" + path.replace('\\', '/') + "/";
        return p.contains("/.git/") || p.contains("/build/") || p.contains("/.gradle/")
                || p.contains("/.idea/") || p.endsWith("/local.properties/")
                || p.endsWith("/.DS_Store/");
    }

    private void uploadTree(String owner, String repo, String branch, String token,
                            String message, List<ProjectFile> files) throws Exception {
        String base = "https://api.github.com/repos/" + enc(owner) + "/" + enc(repo);
        JSONObject ref = request("GET", base + "/git/ref/heads/" + enc(branch), token, null);
        String parentSha = ref.getJSONObject("object").getString("sha");
        JSONObject parentCommit = request("GET", base + "/git/commits/" + parentSha, token, null);
        String baseTree = parentCommit.getJSONObject("tree").getString("sha");

        JSONArray tree = new JSONArray();
        int count = 0;
        for (ProjectFile f : files) {
            JSONObject blobBody = new JSONObject();
            blobBody.put("content", Base64.encodeToString(f.data, Base64.NO_WRAP));
            blobBody.put("encoding", "base64");
            JSONObject blob = request("POST", base + "/git/blobs", token, blobBody);
            JSONObject item = new JSONObject();
            item.put("path", f.path);
            item.put("mode", "100644");
            item.put("type", "blob");
            item.put("sha", blob.getString("sha"));
            tree.put(item);
            count++;
            if (count % 10 == 0) postStatus("در حال آماده‌سازی فایل‌ها: " + count + " از " + files.size());
        }

        JSONObject treeBody = new JSONObject();
        treeBody.put("base_tree", baseTree);
        treeBody.put("tree", tree);
        JSONObject newTree = request("POST", base + "/git/trees", token, treeBody);

        JSONObject commitBody = new JSONObject();
        commitBody.put("message", message);
        commitBody.put("tree", newTree.getString("sha"));
        JSONArray parents = new JSONArray(); parents.put(parentSha);
        commitBody.put("parents", parents);
        JSONObject commit = request("POST", base + "/git/commits", token, commitBody);

        JSONObject update = new JSONObject();
        update.put("sha", commit.getString("sha"));
        update.put("force", false);
        request("PATCH", base + "/git/refs/heads/" + enc(branch), token, update);
    }

    private JSONObject request(String method, String address, String token, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        c.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (stream != null) {
            try (InputStream in = stream) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
        }
        String response = out.toString("UTF-8");
        c.disconnect();
        if (code < 200 || code >= 300)
            throw new Exception("GitHub API (" + code + "): " + response);
        return response.isEmpty() ? new JSONObject() : new JSONObject(response);
    }

    private String enc(String s) throws Exception { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }
}
