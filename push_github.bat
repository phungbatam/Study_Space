git status
git commit -m "Add StudySpace source code"
git push origin main
git rm -r --cached build target
git add .gitignore
git add .
git commit -m "Add gitignore and clean build artifacts"
git push origin main