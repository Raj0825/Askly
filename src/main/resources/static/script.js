const API_BASE = window.location.port === "63342" ? "http://localhost:8080" : "";

let documents = [];
let selectedDocId = null;
let selectedFile = null;

const fileInput = document.getElementById("fileInput");
const dropzone = document.getElementById("dropzone");
const dropzoneTitle = document.getElementById("dropzoneTitle");
const uploadBtn = document.getElementById("uploadBtn");
const uploadStatus = document.getElementById("uploadStatus");
const docBlock = document.getElementById("docBlock");
const docList = document.getElementById("docList");
const askBlock = document.getElementById("askBlock");
const selectedDocLabel = document.getElementById("selectedDocLabel");
const questionInput = document.getElementById("questionInput");
const askBtn = document.getElementById("askBtn");
const scanLine = document.getElementById("scanLine");
const answerBox = document.getElementById("answerBox");
const answerText = document.getElementById("answerText");
const sourcesList = document.getElementById("sourcesList");

function setSelectedFile(file) {
    if (!file) return;
    if (!file.name.toLowerCase().endsWith(".pdf")) {
        setStatus("Only PDF files are supported.", "error");
        return;
    }
    selectedFile = file;
    dropzoneTitle.textContent = file.name;
    uploadBtn.disabled = false;
    setStatus("", null);
}

fileInput.addEventListener("change", () => {
    setSelectedFile(fileInput.files[0]);
});

["dragenter", "dragover"].forEach(eventName => {
    dropzone.addEventListener(eventName, (e) => {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.add("drag-over");
    });
});

["dragleave", "drop"].forEach(eventName => {
    dropzone.addEventListener(eventName, (e) => {
        e.preventDefault();
        e.stopPropagation();
        dropzone.classList.remove("drag-over");
    });
});

dropzone.addEventListener("drop", (e) => {
    const files = e.dataTransfer?.files;
    if (files && files.length > 0) {
        setSelectedFile(files[0]);
    }
});

uploadBtn.addEventListener("click", async () => {
    if (!selectedFile) return;

    const formData = new FormData();
    formData.append("file", selectedFile);

    uploadBtn.disabled = true;
    setStatus("Reading and chunking the document, this can take a moment…", null);

    let uploadSucceeded = false;
    try {
        const response = await fetch(`${API_BASE}/api/documents/upload`, {
            method: "POST",
            body: formData
        });

        if (!response.ok) {
            const errorText = await response.text();
            setStatus(errorText || "Upload failed.", "error");
            return;
        }

        const doc = await response.json();
        documents.unshift(doc);
        renderDocList();
        docBlock.style.display = "block";
        const count = getChunkCount(doc);
        setStatus(`Done — "${doc.fileName}" split into ${count} passages.`, "success");
        uploadSucceeded = true;
        selectedFile = null;
        fileInput.value = "";
        dropzoneTitle.textContent = "Choose a PDF, or drop one here";
    } catch (err) {
        setStatus(`Network error: ${err.message}`, "error");
    } finally {
        uploadBtn.disabled = uploadSucceeded || !selectedFile;
    }
});

function getChunkCount(doc) {
    if (typeof doc.chunkCount === "number") return doc.chunkCount;
    return Array.isArray(doc.chunks) ? doc.chunks.length : 0;
}

function setStatus(message, type) {
    uploadStatus.textContent = message;
    uploadStatus.className = "status-line" + (type ? " " + type : "");
}

function renderDocList() {
    docList.innerHTML = "";
    documents.forEach(doc => {
        const item = document.createElement("div");
        item.className = "doc-item" + (doc.id === selectedDocId ? " selected" : "");

        const nameSpan = document.createElement("span");
        nameSpan.className = "doc-name";
        nameSpan.textContent = doc.fileName;

        const metaSpan = document.createElement("span");
        metaSpan.className = "doc-meta";
        metaSpan.textContent = `${getChunkCount(doc)} passages`;

        item.appendChild(nameSpan);
        item.appendChild(metaSpan);
        item.addEventListener("click", () => selectDocument(doc));
        docList.appendChild(item);
    });
}

function selectDocument(doc) {
    selectedDocId = doc.id;
    renderDocList();
    askBlock.style.display = "block";
    selectedDocLabel.replaceChildren(
        document.createTextNode("Asking about "),
        (() => {
            const strong = document.createElement("strong");
            strong.textContent = doc.fileName;
            return strong;
        })()
    );
    answerBox.style.display = "none";
    questionInput.focus();
}

askBtn.addEventListener("click", askQuestion);
questionInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter") askQuestion();
});

async function askQuestion() {
    const question = questionInput.value.trim();
    if (!question || !selectedDocId) return;

    askBtn.disabled = true;
    scanLine.classList.add("active");
    answerBox.style.display = "none";

    try {
        const response = await fetch(`${API_BASE}/api/documents/ask`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ documentId: selectedDocId, question })
        });

        const rawBody = await response.text();
        let data = rawBody;
        try {
            data = rawBody ? JSON.parse(rawBody) : null;
        } catch {
            // plain-text error response
        }

        if (!response.ok) {
            answerText.textContent = typeof data === "string" && data
                ? data
                : (data?.message || "Something went wrong.");
            sourcesList.innerHTML = "";
            answerBox.style.display = "block";
            return;
        }

        answerText.textContent = data?.answer ?? "";
        sourcesList.innerHTML = "";

        (data?.sourceChunks || []).forEach(source => {
            const div = document.createElement("div");
            div.className = "source-chunk";

            const pageTag = document.createElement("span");
            pageTag.className = "page-tag";
            pageTag.textContent = source.pageNumber ? `Page ${source.pageNumber}` : "Page unknown";

            const contentDiv = document.createElement("div");
            contentDiv.textContent = source.content ?? "";

            div.appendChild(pageTag);
            div.appendChild(contentDiv);
            sourcesList.appendChild(div);
        });

        answerBox.style.display = "block";
    } catch (err) {
        answerText.textContent = `Network error: ${err.message}`;
        sourcesList.innerHTML = "";
        answerBox.style.display = "block";
    } finally {
        askBtn.disabled = false;
        scanLine.classList.remove("active");
    }
}

async function loadExistingDocuments() {
    try {
        const response = await fetch(`${API_BASE}/api/documents`);
        if (!response.ok) return;
        const loaded = await response.json();
        if (Array.isArray(loaded) && loaded.length > 0) {
            documents = loaded;
            renderDocList();
            docBlock.style.display = "block";
        }
    } catch {
        // Ignore startup load failures; user can still upload
    }
}

loadExistingDocuments();
