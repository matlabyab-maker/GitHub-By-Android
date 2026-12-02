# GitHub By Android

An Android application for transferring a selected project folder to a GitHub repository.

## Features in this starter version
- Select a local project folder using Android's document picker.
- Enter GitHub owner, repository, branch, Personal Access Token, and commit message.
- Upload project files through the GitHub Git Database API as a single commit.
- Ignore `.git`, `build`, `.gradle`, and `.idea` directories and `local.properties`.

## GitHub token
Create a fine-grained Personal Access Token with access to the target repository and **Contents: Read and write** permission. The app uses the token for API requests and does not persist it.

## Build
Open this folder in Android Studio and allow Gradle sync. The project uses Android Gradle Plugin 8.7.3 and compile SDK 35.

## Workflow
`.github/workflows/android.yml` runs on pushes to all branches and can also be started manually from Actions.
