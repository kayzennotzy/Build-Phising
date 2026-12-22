import os

root_dir = r"c:\Users\User\Downloads\archive-2026-02-03T072733Z\CLIENT3\app\src\main\java\com\android\support\service\system"
old_pkg = "com.client3.spyware"
new_pkg = "com.android.support.service.system"

for filename in os.listdir(root_dir):
    if filename.endswith(".kt"):
        path = os.path.join(root_dir, filename)
        with open(path, 'r', encoding='utf-8') as f:
            content = f.read()
        
        if old_pkg in content:
            new_content = content.replace(old_pkg, new_pkg)
            with open(path, 'w', encoding='utf-8') as f:
                f.write(new_content)
            print(f"Updated {filename}")
        else:
            print(f"Skipped {filename} (already updated?)")
