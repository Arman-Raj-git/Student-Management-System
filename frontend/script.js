const form = document.getElementById("form");
const rows = document.getElementById("rows");
const search = document.getElementById("search");
const sort = document.getElementById("sort");
const formTitle = document.getElementById("formTitle");
const message = document.getElementById("message");
const saveButton = document.getElementById("save");
const cancelButton = document.getElementById("cancel");
let students = [];
let editingId = null;

async function api(url, options) {
  const response = await fetch(url, options);
  if (!response.ok) throw new Error(await response.text());
  return response.json();
}

async function load() {
  students = await api("/api/students");
  render();
}

function render() {
  showStats();
  const text = search.value.toLowerCase();
  const list = students.filter(s => (s.name + " " + s.course).toLowerCase().includes(text));
  if (sort.value === "marks") list.sort((a, b) => b.marks - a.marks);
  else if (sort.value === "name") list.sort((a, b) => a.name.localeCompare(b.name));
  else list.sort((a, b) => b.id - a.id);

  rows.replaceChildren(...list.map(studentCard));
  if (list.length === 0) {
    rows.append(element("p", "empty", students.length ? "No match found." : "No students yet. Add your first one!"));
  }
}

// Total, average, pass rate (40 and above) and top scorer
function showStats() {
  const count = students.length;
  const sum = students.reduce((total, s) => total + s.marks, 0);
  const passed = students.filter(s => s.marks >= 40).length;
  const best = [...students].sort((a, b) => b.marks - a.marks)[0];
  document.getElementById("total").textContent = count;
  document.getElementById("average").textContent = count ? (sum / count).toFixed(1) : 0;
  document.getElementById("passRate").textContent = (count ? Math.round(passed * 100 / count) : 0) + "%";
  document.getElementById("topper").textContent = best ? best.name : "-";
}

function grade(marks) {
  if (marks >= 80) return ["A", "#34d399"];
  if (marks >= 60) return ["B", "#38bdf8"];
  if (marks >= 40) return ["C", "#fbbf24"];
  return ["F", "#f87171"];
}

function element(tag, className, text = "") {
  const e = document.createElement(tag);
  e.className = className;
  e.textContent = text;
  return e;
}

function studentCard(s) {
  const [letter, color] = grade(s.marks);
  const initials = s.name.split(/\s+/).slice(0, 2).map(word => word[0]).join("").toUpperCase();

  const info = element("div", "info");
  const bar = element("div", "bar");
  const fill = element("i", "");
  fill.style.width = s.marks + "%";
  fill.style.background = color;
  bar.append(fill);
  info.append(element("strong", "", s.name), element("small", "", s.course), bar);

  const badge = element("span", "badge", s.marks + " · " + letter);
  badge.style.background = color;

  const actions = element("div", "actions");
  actions.append(button("Edit", () => startEdit(s)), button("Delete", () => remove(s), "delete"));

  const card = element("div", "card");
  card.append(element("div", "avatar", initials), info, badge, actions);
  return card;
}

function button(label, onClick, className = "") {
  const b = document.createElement("button");
  b.textContent = label;
  b.className = className;
  b.onclick = onClick;
  return b;
}

function startEdit(s) {
  editingId = s.id;
  form.elements.name.value = s.name;
  form.elements.course.value = s.course;
  form.elements.marks.value = s.marks;
  formTitle.textContent = "Edit student";
  saveButton.textContent = "Save changes";
  cancelButton.hidden = false;
}

function resetForm() {
  editingId = null;
  form.reset();
  formTitle.textContent = "New student";
  saveButton.textContent = "Add student";
  cancelButton.hidden = true;
}

async function remove(s) {
  if (!confirm("Delete " + s.name + "?")) return;
  try {
    await api("/api/students/" + s.id, { method: "DELETE" });
    if (editingId === s.id) resetForm();
    await load();
  } catch (e) {
    message.textContent = e.message;
  }
}

form.onsubmit = async event => {
  event.preventDefault();
  message.textContent = "";
  const url = editingId ? "/api/students/" + editingId : "/api/students";
  try {
    await api(url, { method: editingId ? "PUT" : "POST", body: new URLSearchParams(new FormData(form)) });
    resetForm();
    await load();
  } catch (e) {
    message.textContent = e.message;
  }
};

cancelButton.onclick = resetForm;
search.oninput = render;
sort.onchange = render;
load().catch(e => message.textContent = e.message);
