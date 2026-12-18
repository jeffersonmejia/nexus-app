import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Activity,
  AlarmClock,
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  Bell,
  BookOpen,
  CalendarDays,
  Check,
  CheckCheck,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Circle,
  CircleCheck,
  Clock3,
  FileText,
  Filter,
  FolderKanban,
  GraduationCap,
  LayoutDashboard,
  ListTodo,
  LogOut,
  Menu,
  MessageCircle,
  MoreHorizontal,
  Network,
  Palette,
  Plus,
  Search,
  Send,
  Settings2,
  Sun,
  Target,
  Upload,
  X,
} from "lucide-react";
import api from "./api";

const seedTasks = [
  {
    id: 1,
    title: "Ensayo de literatura latinoamericana",
    course: "Literatura",
    date: "2026-10-21",
    time: "23:59",
    priority: "Alta",
    done: false,
    color: "violet",
  },
  {
    id: 2,
    title: "Resolver ejercicios · capítulo 8",
    course: "Cálculo II",
    date: "2026-10-22",
    time: "18:00",
    priority: "Media",
    done: false,
    color: "blue",
  },
  {
    id: 3,
    title: "Preparar exposición de biología",
    course: "Biología",
    date: "2026-10-23",
    time: "10:30",
    priority: "Alta",
    done: false,
    color: "green",
  },
  {
    id: 4,
    title: "Lectura: sistemas distribuidos",
    course: "Arquitectura",
    date: "2026-10-24",
    time: "20:00",
    priority: "Baja",
    done: true,
    color: "orange",
  },
];
const seedProjects = [
  {
    name: "Investigación de ecosistemas",
    course: "Biología",
    progress: 68,
    color: "green",
    due: "28 oct",
    steps: "4 de 6 etapas",
  },
  {
    name: "App de gestión universitaria",
    course: "Ingeniería de software",
    progress: 42,
    color: "violet",
    due: "04 nov",
    steps: "3 de 7 etapas",
  },
  {
    name: "Análisis de datos urbanos",
    course: "Estadística",
    progress: 25,
    color: "blue",
    due: "12 nov",
    steps: "2 de 8 etapas",
  },
];
const weekdays = ["Lun", "Mar", "Mié", "Jue", "Vie"];
const schedule = [
  {
    hour: "08:00",
    cells: [
      ["Cálculo II", "Aula 302", "blue"],
      null,
      ["Cálculo II", "Aula 302", "blue"],
      null,
      ["Cálculo II", "Aula 302", "blue"],
    ],
  },
  {
    hour: "09:00",
    cells: [
      ["Biología", "Lab. 2", "green"],
      ["Literatura", "Aula 105", "violet"],
      null,
      ["Literatura", "Aula 105", "violet"],
      ["Biología", "Lab. 2", "green"],
    ],
  },
  {
    hour: "10:00",
    cells: [
      null,
      ["Arquitectura", "Aula 401", "orange"],
      ["Biología", "Lab. 2", "green"],
      null,
      ["Arquitectura", "Aula 401", "orange"],
    ],
  },
  {
    hour: "11:00",
    cells: [
      ["Arquitectura", "Aula 401", "orange"],
      null,
      null,
      ["Cálculo II", "Aula 302", "blue"],
      null,
    ],
  },
];
const initialMessages = [
  {
    role: "assistant",
    text: "¡Hola, Maiquel! Soy tu asistente de estudio. Puedo ayudarte a entender tus materiales o crear un plan de estudio. ¿Qué necesitas hoy?",
  },
];
const today = "2026-10-20";
function read(key, fallback) {
  try {
    return JSON.parse(localStorage.getItem(key)) ?? fallback;
  } catch {
    return fallback;
  }
}
function IconButton({ children, label, onClick, className = "" }) {
  return (
    <button
      className={`icon-button ${className}`}
      aria-label={label}
      title={label}
      onClick={onClick}
    >
      {children}
    </button>
  );
}
function Progress({ value, color = "violet" }) {
  return (
    <div className="progress-track">
      <span
        className={`progress-fill ${color}`}
        style={{ width: `${value}%` }}
      />
    </div>
  );
}
function Tag({ children, color = "neutral" }) {
  return <span className={`tag ${color}`}>{children}</span>;
}
function App() {
  const [authenticated, setAuthenticated] = useState(() =>
      Boolean(localStorage.getItem("nexus_token")),
    ),
    [view, setView] = useState("Inicio"),
    [homeSection, setHomeSection] = useState("Resumen"),
    [tasks, setTasks] = useState(() => read("nexus_tasks", seedTasks)),
    [projects, setProjects] = useState(() =>
      read("nexus_projects", seedProjects),
    ),
    [files, setFiles] = useState(() => read("nexus_files", [])),
    [scheduleEvents, setScheduleEvents] = useState([]),
    [messages, setMessages] = useState(initialMessages),
    [query, setQuery] = useState(""),
    [filter, setFilter] = useState("Todas"),
    [modal, setModal] = useState(false),
    [mobileNav, setMobileNav] = useState(false),
    [toast, setToast] = useState(""),
    [input, setInput] = useState(""),
    [sending, setSending] = useState(false),
    [dark, setDark] = useState(() => read("nexus_dark", false)),
    [accent, setAccent] = useState(() => read("nexus_accent", "blue")),
    [themeMenu, setThemeMenu] = useState(false),
    [groups, setGroups] = useState({
      general: false,
      organization: false,
      study: false,
    }),
    [darkBubble, setDarkBubble] = useState(false),
    [selectedDay, setSelectedDay] = useState(20),
    [weekOffset, setWeekOffset] = useState(0);
  const fileRef = useRef(null),
    chatEnd = useRef(null),
    dataLoadStarted = useRef(false);
  useEffect(() => {
    if (!authenticated || dataLoadStarted.current) return;
    dataLoadStarted.current = true;
    const load = async (path, cached, setter) => {
      const { data } = await api.get(path);
      const items = Array.isArray(data) ? data : (data.content ?? []);
      if (items.length || !cached.length) {
        setter(items);
        return;
      }
      const migrated = await Promise.all(
        cached.map((item) => api.post(path, item)),
      );
      setter(migrated.map((response) => response.data));
    };
    Promise.all([
      load("/tasks", tasks, setTasks),
      load("/projects", projects, setProjects),
      load("/documents", files, setFiles),
      api.get("/schedule").then(({ data }) => {
        const items = Array.isArray(data) ? data : (data.content ?? []);
        setScheduleEvents(items);
      }),
      api.get("/assistant/messages").then(({ data }) => {
        const items = Array.isArray(data) ? data : (data.content ?? []);
        if (items.length)
          setMessages([
            initialMessages[0],
            ...items.flatMap((message) => [
              { role: "user", text: message.question },
              { role: "assistant", text: message.answer },
            ]),
          ]);
      }),
    ]).catch(() => notify("No se pudo cargar la información del servidor."));
  }, [authenticated]);
  useEffect(
    () => localStorage.setItem("nexus_tasks", JSON.stringify(tasks)),
    [tasks],
  );
  useEffect(
    () => localStorage.setItem("nexus_projects", JSON.stringify(projects)),
    [projects],
  );
  useEffect(
    () => localStorage.setItem("nexus_files", JSON.stringify(files)),
    [files],
  );
  useEffect(() => {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
    localStorage.setItem("nexus_dark", JSON.stringify(dark));
  }, [dark]);
  useEffect(() => {
    document.documentElement.dataset.accent = accent;
    localStorage.setItem("nexus_accent", JSON.stringify(accent));
  }, [accent]);
  useEffect(() => {
    chatEnd.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages]);
  useEffect(() => {
    const handler = () => {
      setAuthenticated(false);
      dataLoadStarted.current = false;
      notify("Tu sesión expiró. Inicia sesión de nuevo.");
    };
    window.addEventListener("nexus:unauthorized", handler);
    return () => window.removeEventListener("nexus:unauthorized", handler);
  }, []);
  function notify(text) {
    setToast(text);
    window.clearTimeout(notify.timer);
    notify.timer = window.setTimeout(() => setToast(""), 2800);
  }
  function toggleDark() {
    setDark((v) => !v);
    setDarkBubble(true);
    window.setTimeout(() => setDarkBubble(false), 520);
  }
  const pending = tasks.filter((t) => !t.done).length,
    completed = tasks.filter((t) => t.done).length,
    overdue = tasks.filter((t) => !t.done && t.date < today).length;
  const filteredTasks = useMemo(
    () =>
      tasks.filter(
        (t) =>
          (filter === "Todas" ||
            (filter === "Pendientes" ? !t.done : t.done)) &&
          `${t.title} ${t.course}`.toLowerCase().includes(query.toLowerCase()),
      ),
    [tasks, filter, query],
  );
  async function toggleTask(id) {
    const task = tasks.find((item) => item.id === id);
    if (!task) return;
    try {
      const { data } = await api.put(`/tasks/${id}`, {
        ...task,
        done: !task.done,
      });
      setTasks((v) => v.map((item) => (item.id === id ? data : item)));
    } catch {
      notify("No se pudo actualizar la actividad.");
    }
  }
  async function addTask(e) {
    e.preventDefault();
    const data = new FormData(e.currentTarget);
    try {
      const { data: task } = await api.post("/tasks", {
        title: data.get("title"),
        course: data.get("course") || "Personal",
        date: data.get("date") || today,
        time: data.get("time") || "18:00",
        priority: data.get("priority"),
        done: false,
        color: "violet",
      });
      setTasks((v) => [task, ...v]);
      setModal(false);
      notify("Actividad creada");
    } catch {
      notify("No se pudo crear la actividad.");
    }
  }
  async function deleteTask(id) {
    try {
      await api.delete(`/tasks/${id}`);
      setTasks((v) => v.filter((t) => t.id !== id));
      notify("Actividad eliminada");
    } catch {
      notify("No se pudo eliminar la actividad.");
    }
  }
  async function createProject(project) {
    try {
      const { data } = await api.post("/projects", project);
      setProjects((v) => [data, ...v]);
      notify("Proyecto creado");
      return true;
    } catch {
      notify("No se pudo crear el proyecto.");
      return false;
    }
  }
  async function advanceProject(project) {
    const updated = {
      ...project,
      progress: Math.min(100, project.progress + 10),
    };
    try {
      const { data } = await api.put(`/projects/${project.id}`, updated);
      setProjects((v) =>
        v.map((item) => (item.id === project.id ? data : item)),
      );
    } catch {
      notify("No se pudo actualizar el proyecto.");
    }
  }
  async function deleteProject(id) {
    try {
      await api.delete(`/projects/${id}`);
      setProjects((v) => v.filter((item) => item.id !== id));
      notify("Proyecto eliminado");
    } catch {
      notify("No se pudo eliminar el proyecto.");
    }
  }
  async function deleteDocument(id) {
    try {
      await api.delete(`/documents/${id}`);
      setFiles((v) => v.filter((item) => item.id !== id));
      notify("Documento eliminado");
    } catch {
      notify("No se pudo eliminar el documento.");
    }
  }
  async function uploadFile(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    if (file.type !== "application/pdf") {
      notify("Selecciona un archivo PDF");
      return;
    }
    if (file.size > 20 * 1024 * 1024) {
      notify("El PDF debe pesar menos de 20 MB");
      event.target.value = "";
      return;
    }
    let text = "";
    try {
      const pdfjs = await import("pdfjs-dist");
      pdfjs.GlobalWorkerOptions.workerSrc = `https://cdnjs.cloudflare.com/ajax/libs/pdf.js/${pdfjs.version}/pdf.worker.min.mjs`;
      const doc = await pdfjs.getDocument({ data: await file.arrayBuffer() })
        .promise;
      for (let i = 1; i <= Math.min(doc.numPages, 8); i++) {
        const page = await doc.getPage(i);
        const content = await page.getTextContent();
        text += content.items.map((item) => item.str).join(" ") + "\n";
      }
    } catch {
      text = "No se pudo extraer el texto automáticamente en este navegador.";
    }
    try {
      const document = {
        name: file.name,
        size: (file.size / 1024 / 1024).toFixed(1),
        pages: Math.max(1, (text.match(/\n/g) || []).length + 1),
        text: text.slice(0, 100000),
        added: new Date().toLocaleDateString("es-EC"),
      };
      const { data } = await api.post("/documents", document);
      setFiles((v) => [data, ...v]);
      notify("Documento añadido a tu biblioteca");
    } catch {
      notify("No se pudo guardar el documento en el servidor.");
    } finally {
      event.target.value = "";
    }
  }
  async function sendMessage(eventOrQuestion, context = "") {
    if (eventOrQuestion?.preventDefault) eventOrQuestion.preventDefault();
    const userText = (
      typeof eventOrQuestion === "string" ? eventOrQuestion : input
    ).trim();
    if (!userText || sending) return;
    setMessages((v) => [...v, { role: "user", text: userText }]);
    if (typeof eventOrQuestion !== "string") setInput("");
    setSending(true);
    try {
      const { data } = await api.post(
        "/assistant/messages",
        {
          question: userText,
          context,
        },
        { timeout: 45000 },
      );
      setMessages((v) => [...v, { role: "assistant", text: data.answer }]);
    } catch (error) {
      const message =
        error.response?.data?.message ||
        "No se pudo conectar con Nexus. Comprueba que el backend esté iniciado e inténtalo de nuevo.";
      setMessages((v) => [...v, { role: "assistant", text: message }]);
    } finally {
      setSending(false);
    }
  }
  function askAboutDocument(document) {
    setView("Asistente IA");
    const question = `Ayúdame a estudiar el documento “${document.name}”.`;
    sendMessage(question, document.text);
  }
  async function authenticate(credentials) {
    try {
      const { mode, ...payload } = credentials;
      const { data } = await api.post(
        mode === "register" ? "/auth/register" : "/auth/login",
        payload,
      );
      localStorage.setItem("nexus_token", data.token);
      dataLoadStarted.current = false;
      setAuthenticated(true);
    } catch (error) {
      throw new Error(
        error.response?.data?.message ||
          "No se pudo iniciar sesión. Revisa tus datos.",
      );
    }
  }
  function logout() {
    localStorage.removeItem("nexus_token");
    localStorage.removeItem("nexus_tasks");
    localStorage.removeItem("nexus_projects");
    localStorage.removeItem("nexus_files");
    setTasks([]);
    setProjects([]);
    setFiles([]);
    setScheduleEvents([]);
    setMessages(initialMessages);
    dataLoadStarted.current = false;
    setAuthenticated(false);
    setView("Inicio");
  }
  function nav(name) {
    setView(name);
    setMobileNav(false);
  }
  if (!authenticated) return <AuthPanel onAuthenticate={authenticate} />;
  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileNav ? "open" : ""}`}>
        <div className="brand">
          <div className="brand-mark">
            <Network size={19} />
          </div>
          <span>NEXUS</span>
          <button className="mobile-close" onClick={() => setMobileNav(false)}>
            <X size={20} />
          </button>
        </div>
        <div className="nav-groups">
          <nav className="home-link">
            <button
              className={view === "Inicio" ? "nav-item active" : "nav-item"}
              onClick={() => nav("Inicio")}
            >
              <LayoutDashboard size={19} />
              <span>Inicio</span>
            </button>
          </nav>
          {[
            [
              "organization",
              "ORGANIZACIÓN",
              [
                ["Mis tareas", ListTodo],
                ["Planificador", CalendarDays],
                ["Proyectos", FolderKanban],
              ],
            ],
            [
              "study",
              "ESTUDIO",
              [
                ["Asistente IA", MessageCircle],
                ["Documentos", FileText],
              ],
            ],
          ].map(([key, label, items]) => (
            <div className="nav-dropdown" key={key}>
              <button
                className="dropdown-toggle"
                aria-expanded={groups[key]}
                aria-controls={`menu-${key}`}
                onClick={() => {
                  const expanded = !groups[key];
                  setGroups({
                    general: false,
                    organization: false,
                    study: false,
                    [key]: expanded,
                  });
                }}
              >
                <span>{label}</span>
                <ChevronDown size={18} className={groups[key] ? "open" : ""} />
              </button>
              {groups[key] && (
                <nav id={`menu-${key}`}>
                  {items.map(([name, Icon]) => (
                    <button
                      key={name}
                      className={view === name ? "nav-item active" : "nav-item"}
                      onClick={() => nav(name)}
                    >
                      <Icon size={19} />
                      <span>{name}</span>
                      {name === "Mis tareas" && (
                        <small className="nav-count">{pending}</small>
                      )}
                    </button>
                  ))}
                </nav>
              )}
            </div>
          ))}
        </div>
        <div className="sidebar-bottom">
          <button
            className="nav-item settings"
            onClick={() => notify("Configuración disponible próximamente")}
          >
            <Settings2 size={19} />
            Configuración
          </button>
          <button
            type="button"
            className="profile profile-button"
            aria-label="Cerrar sesión"
            title="Cerrar sesión"
            onClick={logout}
          >
            <div className="profile-avatar">M</div>
            <div className="profile-meta">
              <b>Maiquel</b>
              <small>Estudiante</small>
            </div>
            <MoreHorizontal size={20} />
          </button>
        </div>
      </aside>
      {mobileNav && (
        <button
          className="scrim"
          aria-label="Cerrar menú"
          onClick={() => setMobileNav(false)}
        />
      )}
      <main className="main-area">
        <header className="topbar">
          <div className="top-left">
            {view === "Inicio" && (
              <nav
                className="section-switcher"
                aria-label="Secciones de inicio"
              >
                {[
                  ["Resumen", LayoutDashboard],
                  ["Pendientes", ListTodo],
                  ["Actividad", Activity],
                ].map(([name, Icon]) => (
                  <button
                    key={name}
                    className={homeSection === name ? "active" : ""}
                    onClick={() => setHomeSection(name)}
                  >
                    <Icon size={16} />
                    <span>{name}</span>
                  </button>
                ))}
              </nav>
            )}
          </div>
          <div className="top-actions">
            <label className="searchbox">
              <Search size={17} />
              <input
                placeholder="Buscar en tu espacio..."
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
              <kbd>⌘ K</kbd>
            </label>
            <div className="theme-picker">
              <IconButton
                label="Cambiar color del tema"
                onClick={() => setThemeMenu((v) => !v)}
                className="theme-picker-button"
              >
                <Palette size={18} />
              </IconButton>
              {themeMenu && (
                <div className="theme-menu" aria-label="Colores del tema">
                  {[
                    ["blue", "Azul"],
                    ["purple", "Violeta"],
                    ["green", "Verde"],
                    ["orange", "Naranja"],
                    ["red", "Rojo"],
                    ["teal", "Turquesa"],
                    ["pink", "Rosa"],
                    ["indigo", "Índigo"],
                    ["lime", "Lima"],
                  ].map(([value, label]) => (
                    <button
                      key={value}
                      aria-label={label}
                      title={label}
                      className={`theme-swatch ${value} ${accent === value ? "selected" : ""}`}
                      onClick={() => {
                        setAccent(value);
                        setThemeMenu(false);
                      }}
                    />
                  ))}
                </div>
              )}
            </div>
            <IconButton
              label={dark ? "Activar tema claro" : "Activar tema oscuro"}
              onClick={toggleDark}
            >
              {dark ? <Sun size={19} /> : <span className="moon">◐</span>}
            </IconButton>
            <IconButton
              label="Notificaciones"
              onClick={() => notify("No tienes notificaciones nuevas")}
              className="notification"
            >
              <Bell size={19} />
              <i />
            </IconButton>
            <div className="top-avatar">M</div>
          </div>
        </header>
        <div
          className={"page-content " + (view === "Inicio" ? "home-page" : "")}
        >
          {view === "Inicio" && (
            <Dashboard
              section={homeSection}
              tasks={tasks}
              projects={projects}
              pending={pending}
              completed={completed}
              overdue={overdue}
              onNavigate={nav}
              onAdd={() => setModal(true)}
              onToggle={toggleTask}
              onDelete={deleteTask}
            />
          )}
          {view === "Mis tareas" && (
            <TasksPage
              tasks={filteredTasks}
              filter={filter}
              setFilter={setFilter}
              onToggle={toggleTask}
              onDelete={deleteTask}
              onAdd={() => setModal(true)}
            />
          )}
          {view === "Planificador" && (
            <Planner
              tasks={tasks}
              events={scheduleEvents}
              selectedDay={selectedDay}
              setSelectedDay={setSelectedDay}
              offset={weekOffset}
              setOffset={setWeekOffset}
              onAdd={() => setModal(true)}
            />
          )}
          {view === "Proyectos" && (
            <ProjectsPage
              projects={projects}
              onCreate={createProject}
              onAdvance={advanceProject}
              onDelete={deleteProject}
            />
          )}
          {view === "Asistente IA" && (
            <Assistant
              messages={messages}
              input={input}
              setInput={setInput}
              onSend={sendMessage}
              sending={sending}
              endRef={chatEnd}
            />
          )}
          {view === "Documentos" && (
            <Documents
              files={files}
              fileRef={fileRef}
              onUpload={uploadFile}
              onDelete={deleteDocument}
              onAsk={askAboutDocument}
            />
          )}
        </div>
      </main>
      {modal && (
        <div
          className="modal-backdrop"
          onMouseDown={(e) => e.target === e.currentTarget && setModal(false)}
        >
          <form className="modal" onSubmit={addTask}>
            <div className="modal-head">
              <div>
                <span className="eyebrow">ORGANIZA TU DÍA</span>
                <h2>Nueva actividad</h2>
              </div>
              <IconButton label="Cerrar" onClick={() => setModal(false)}>
                <X size={19} />
              </IconButton>
            </div>
            <label className="field-label">
              Nombre de la actividad
              <input
                name="title"
                required
                placeholder="Ej. Repasar álgebra lineal"
                autoFocus
              />
            </label>
            <label className="field-label">
              Materia
              <input name="course" placeholder="Ej. Matemáticas" />
            </label>
            <div className="field-row">
              <label className="field-label">
                Fecha
                <input
                  name="date"
                  type="date"
                  defaultValue="2026-10-21"
                  required
                />
              </label>
              <label className="field-label">
                Hora
                <input name="time" type="time" defaultValue="18:00" />
              </label>
            </div>
            <label className="field-label">
              Prioridad
              <select name="priority">
                <option>Media</option>
                <option>Alta</option>
                <option>Baja</option>
              </select>
            </label>
            <div className="modal-actions">
              <button
                type="button"
                className="button secondary"
                onClick={() => setModal(false)}
              >
                Cancelar
              </button>
              <button className="button primary">
                <Plus size={17} /> Crear actividad
              </button>
            </div>
          </form>
        </div>
      )}
      {darkBubble && <span className="dark-bubble" />}
      {toast && (
        <div className="toast">
          <Check size={17} />
          {toast}
        </div>
      )}
    </div>
  );
}
function AuthPanel({ onAuthenticate }) {
  const [mode, setMode] = useState("login"),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(false);
  async function submit(event) {
    event.preventDefault();
    setError("");
    setLoading(true);
    const form = new FormData(event.currentTarget);
    const credentials = {
      mode,
      email: String(form.get("email")).trim(),
      password: String(form.get("password")),
    };
    if (mode === "register") {
      credentials.name = String(form.get("name")).trim();
    }
    try {
      await onAuthenticate(credentials);
    } catch (exception) {
      setError(exception.message);
    } finally {
      setLoading(false);
    }
  }
  return (
    <main className="auth-page">
      <section className="panel auth-card">
        <div className="brand auth-brand">
          <div className="brand-mark">
            <Network size={19} />
          </div>
          <span>NEXUS</span>
        </div>
        <span className="eyebrow">ESPACIO DE ESTUDIO</span>
        <h1>{mode === "login" ? "Inicia sesión" : "Crea tu cuenta"}</h1>
        <p>
          {mode === "login"
            ? "Accede a tus tareas, proyectos y documentos."
            : "Separa tus actividades y materiales por estudiante."}
        </p>
        <form onSubmit={submit}>
          {mode === "register" && (
            <label className="field-label">
              Nombre
              <input
                name="name"
                required
                maxLength="120"
                placeholder="Tu nombre"
              />
            </label>
          )}
          <label className="field-label">
            Correo electrónico
            <input
              name="email"
              type="email"
              required
              placeholder="estudiante@ejemplo.com"
            />
          </label>
          <label className="field-label">
            Contraseña
            <input
              name="password"
              type="password"
              required
              minLength="8"
              placeholder="Mínimo 8 caracteres"
            />
          </label>
          {error && (
            <p className="auth-error" role="alert">
              {error}
            </p>
          )}
          <button className="button primary auth-submit" disabled={loading}>
            {loading
              ? "Procesando…"
              : mode === "login"
                ? "Iniciar sesión"
                : "Registrarme"}
          </button>
        </form>
        <button
          className="text-link auth-switch"
          onClick={() => {
            setMode(mode === "login" ? "register" : "login");
            setError("");
          }}
        >
          {mode === "login"
            ? "¿No tienes cuenta? Regístrate"
            : "¿Ya tienes cuenta? Inicia sesión"}
        </button>
      </section>
    </main>
  );
}
function PageHeading({ eyebrow, title, subtitle, action }) {
  return (
    <div className="page-heading">
      <div>
        <span className="eyebrow">{eyebrow}</span>
        <h1>{title}</h1>
        {subtitle && <p>{subtitle}</p>}
      </div>
      {action}
    </div>
  );
}
function Dashboard({
  section,
  tasks,
  projects,
  pending,
  completed,
  overdue,
  onNavigate,
  onAdd,
  onToggle,
  onDelete,
}) {
  const percent = tasks.length
    ? Math.round((completed / tasks.length) * 100)
    : 0;
  const week = [
    { label: "Lun", day: "2026-10-19" },
    { label: "Mar", day: "2026-10-20" },
    { label: "Mié", day: "2026-10-21" },
    { label: "Jue", day: "2026-10-22" },
    { label: "Vie", day: "2026-10-23" },
    { label: "Sáb", day: "2026-10-24" },
    { label: "Dom", day: "2026-10-25" },
  ].map((d) => ({ ...d, value: tasks.filter((t) => t.date === d.day).length }));
  const maxWeek = Math.max(1, ...week.map((d) => d.value));
  const status = [
    { label: "Pendientes", value: pending, tone: "violet" },
    { label: "Completadas", value: completed, tone: "green" },
    { label: "Vencidas", value: overdue, tone: "red" },
  ];
  const maxStatus = Math.max(1, ...status.map((d) => d.value));
  return (
    <>
      <PageHeading
        eyebrow="MARTES, 20 DE OCTUBRE"
        title={section}
        subtitle={
          section === "Resumen"
            ? "Aquí tienes el resumen de tu actividad académica."
            : section === "Pendientes"
              ? "Organiza las actividades que todavía debes completar."
              : "Revisa el ritmo de tu semana."
        }
        action={
          <button className="button primary" onClick={onAdd}>
            <Plus size={18} /> Nueva actividad
          </button>
        }
      />
      {section === "Resumen" && (
        <section className="dashboard-section summary-section">
          <div className="section-heading">
            <div>
              <h2>Resumen</h2>
              <p>Tu actividad académica de un vistazo</p>
            </div>
          </div>
          <div className="stats-grid">
            <StatCard
              label="Tareas pendientes"
              value={pending}
              note="por completar"
              icon={ListTodo}
              tone="violet"
              trend="Esta semana"
            />
            <StatCard
              label="Completadas"
              value={completed}
              note="en total"
              icon={CircleCheck}
              tone="green"
              trend={`${percent}% de avance`}
            />
            <StatCard
              label="Actividades vencidas"
              value={overdue}
              note="requieren atención"
              icon={AlarmClock}
              tone="red"
              trend={overdue ? "Revisa tus fechas" : "Al día"}
            />
            <StatCard
              label="Próximo compromiso"
              value="Mañana"
              note="Ensayo de literatura"
              icon={CalendarDays}
              tone="blue"
              trend="23:59 · Literatura"
            />
          </div>
        </section>
      )}
      {section === "Actividad" && (
        <section className="dashboard-section activity-section">
          <div className="charts-grid">
            <section className="panel chart-panel">
              <div className="panel-head">
                <div>
                  <h3>Entregas por día</h3>
                  <p>Actividades programadas esta semana</p>
                </div>
                <CalendarDays size={17} />
              </div>
              <div className="vertical-chart">
                {week.map((d, i) => (
                  <div className="chart-column" key={d.day}>
                    <b>{d.value}</b>
                    <div className="chart-track">
                      <span
                        className={i === 1 ? "chart-bar today" : "chart-bar"}
                        style={{
                          height: `${d.value ? Math.max(12, (d.value / maxWeek) * 100) : 0}%`,
                        }}
                      />
                    </div>
                    <small>{d.label}</small>
                  </div>
                ))}
              </div>
            </section>
            <section className="panel chart-panel">
              <div className="panel-head">
                <div>
                  <h3>Estado de tareas</h3>
                  <p>Distribución actual</p>
                </div>
                <Activity size={17} />
              </div>
              <div className="vertical-chart status-chart">
                {status.map((d) => (
                  <div className="chart-column" key={d.label}>
                    <b>{d.value}</b>
                    <div className="chart-track">
                      <span
                        className={`chart-bar ${d.tone}`}
                        style={{
                          height: `${d.value ? Math.max(12, (d.value / maxStatus) * 100) : 0}%`,
                        }}
                      />
                    </div>
                    <small>{d.label}</small>
                  </div>
                ))}
              </div>
            </section>
          </div>
        </section>
      )}
      {section === "Pendientes" && (
        <section className="dashboard-section pending-section">
          <div className="section-heading">
            <div>
              <h2>Pendientes</h2>
              <p>Próximas actividades que requieren tu atención</p>
            </div>
            <button
              className="text-link"
              onClick={() => onNavigate("Mis tareas")}
            >
              Ver todas <ArrowRight size={15} />
            </button>
          </div>
          <section className="panel tasks-panel">
            <div className="task-list">
              {tasks
                .filter((t) => !t.done)
                .slice(0, 4)
                .map((t) => (
                  <TaskRow
                    key={t.id}
                    task={t}
                    onToggle={onToggle}
                    onDelete={onDelete}
                  />
                ))}
              {pending === 0 && <div className="empty-state">Todo listo.</div>}
            </div>
            <button className="add-inline" onClick={onAdd}>
              <Plus size={16} /> Añadir actividad
            </button>
          </section>
        </section>
      )}
    </>
  );
}
function StatCard({ label, value, note, icon: Icon, tone, trend }) {
  return (
    <article className="stat-card">
      <div className={`stat-icon ${tone}`}>
        <Icon size={19} />
      </div>
      <span className="stat-trend">{trend}</span>
      <div className="stat-number">{value}</div>
      <div className="stat-label">{label}</div>
      <div className="stat-note">{note}</div>
    </article>
  );
}
function TaskRow({ task, onToggle, onDelete }) {
  return (
    <div className={`task-row ${task.done ? "is-done" : ""}`}>
      <button
        className={`task-check ${task.done ? "checked" : ""}`}
        aria-label={task.done ? "Marcar pendiente" : "Marcar completada"}
        onClick={() => onToggle(task.id)}
      >
        {task.done && <Check size={14} />}
      </button>
      <div className={`task-color ${task.color}`} />
      <div className="task-main">
        <b>{task.title}</b>
        <span>{task.course}</span>
      </div>
      <div className="task-due">
        <CalendarDays size={14} />
        {new Date(`${task.date}T12:00:00`).toLocaleDateString("es-EC", {
          day: "numeric",
          month: "short",
        })}
        <span>· {task.time}</span>
      </div>
      <Tag color={task.priority.toLowerCase()}>{task.priority}</Tag>
      <IconButton
        label="Eliminar actividad"
        className="row-more"
        onClick={() => onDelete(task.id)}
      >
        <MoreHorizontal size={18} />
      </IconButton>
    </div>
  );
}
function TasksPage({ tasks, filter, setFilter, onToggle, onDelete, onAdd }) {
  return (
    <>
      <PageHeading
        eyebrow="ORGANIZA TU CARGA"
        title="Mis tareas"
        subtitle="Un lugar para todo lo que tienes por hacer."
        action={
          <button className="button primary" onClick={onAdd}>
            <Plus size={18} /> Nueva actividad
          </button>
        }
      />
      <section className="panel full-panel">
        <div className="list-toolbar">
          <div className="segmented">
            {["Todas", "Pendientes", "Completadas"].map((x) => (
              <button
                key={x}
                className={filter === x ? "selected" : ""}
                onClick={() => setFilter(x)}
              >
                {x}
              </button>
            ))}
          </div>
          <button className="button secondary small-button">
            <Filter size={15} /> Filtrar
          </button>
        </div>
        <div className="task-list">
          {tasks.map((t) => (
            <TaskRow
              key={t.id}
              task={t}
              onToggle={onToggle}
              onDelete={onDelete}
            />
          ))}
          {tasks.length === 0 && (
            <div className="empty-state">No hay actividades en esta vista.</div>
          )}
        </div>
        <div className="list-footer">Mostrando {tasks.length} actividades</div>
      </section>
    </>
  );
}
function Planner({
  tasks,
  events,
  selectedDay,
  setSelectedDay,
  offset,
  setOffset,
  onAdd,
}) {
  const days = Array.from({ length: 7 }, (_, i) => 19 + i + offset * 7);
  const dayTasks = tasks.filter(
    (t) => Number(t.date.slice(-2)) === selectedDay,
  );
  const dayEvents = events.filter(
    (e) => Number(e.date.slice(-2)) === selectedDay,
  );
  return (
    <section className="panel planner-panel">
      <div className="planner-toolbar">
        <div>
          <button className="icon-button" onClick={() => setOffset(offset - 1)}>
            <ChevronLeft size={19} />
          </button>
          <button className="icon-button" onClick={() => setOffset(offset + 1)}>
            <ChevronRight size={19} />
          </button>
          <b>
            {offset === 0
              ? "Octubre 2026"
              : `Semana ${offset > 0 ? "+" : ""}${offset}`}
          </b>
        </div>
        <button
          className="button secondary small-button"
          onClick={() => setOffset(0)}
        >
          Hoy
        </button>
        <button className="button primary small-button" onClick={onAdd}>
          <Plus size={16} /> Añadir
        </button>
      </div>
      <div className="calendar-strip">
        {["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"].map((d, i) => (
          <button
            key={d}
            className={`${selectedDay === days[i] ? "selected" : ""} ${days[i] === 20 ? "today" : ""}`}
            onClick={() => setSelectedDay(days[i])}
          >
            <small>{d}</small>
            <b>{days[i]}</b>
            <i />
          </button>
        ))}
      </div>
      <div className="agenda-title">
        <div>
          <h2>Martes, {selectedDay} de octubre</h2>
          <p>{dayTasks.length + dayEvents.length} compromisos programados</p>
        </div>
        <button className="text-link" onClick={onAdd}>
          <Plus size={16} /> Añadir
        </button>
      </div>
      <div className="agenda-list">
        {[
          "08:00",
          "09:00",
          "10:00",
          "11:00",
          "12:00",
          "13:00",
          "14:00",
          "15:00",
        ].map((hour, i) => (
          <div className="agenda-hour" key={hour}>
            <span>{hour}</span>
            <div>
              {i === 1 && (
                <div className="agenda-event blue">
                  <b>Cálculo II</b>
                  <small>Aula 302 · Prof. Herrera</small>
                </div>
              )}
              {i === 3 && (
                <div className="agenda-event green">
                  <b>Biología</b>
                  <small>Laboratorio 2 · Prof. Ruiz</small>
                </div>
              )}
              {i === 6 &&
                dayTasks.slice(0, 1).map((t) => (
                  <div className="agenda-event violet" key={t.id}>
                    <b>{t.title}</b>
                    <small>
                      {t.course} · Entrega {t.time}
                    </small>
                  </div>
                ))}
              {i === 4 &&
                dayEvents.slice(0, 2).map((e) => (
                  <div className="agenda-event orange" key={e.id}>
                    <b>{e.title}</b>
                    <small>
                      {e.course} · {e.type.label || e.type}
                    </small>
                  </div>
                ))}
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
function ProjectsPage({ projects, onCreate, onAdvance, onDelete }) {
  const [show, setShow] = useState(false);
  return (
    <>
      <PageHeading
        eyebrow="AVANZA EN EQUIPO O A TU RITMO"
        title="Proyectos"
        subtitle="Divide tus metas grandes en etapas alcanzables."
        action={
          <button className="button primary" onClick={() => setShow(true)}>
            <Plus size={18} /> Nuevo proyecto
          </button>
        }
      />
      <div className="projects-grid">
        {projects.map((p) => (
          <article className="panel project-card" key={p.id}>
            <div className={`project-icon large ${p.color}`}>
              <FolderKanban size={20} />
            </div>
            <button
              className="more-dots"
              aria-label={`Eliminar ${p.name}`}
              onClick={() => onDelete(p.id)}
            >
              ×
            </button>
            <Tag color={p.color}>{p.course}</Tag>
            <h2>{p.name}</h2>
            <p>{p.steps} completadas</p>
            <div className="project-progress-label">
              <span>Progreso</span>
              <b>{p.progress}%</b>
            </div>
            <Progress value={p.progress} color={p.color} />
            <div className="project-card-foot">
              <span>
                <CalendarDays size={15} /> Entrega {p.due}
              </span>
              <button className="text-link" onClick={() => onAdvance(p)}>
                Avanzar <ArrowRight size={15} />
              </button>
            </div>
          </article>
        ))}
        <button className="create-project" onClick={() => setShow(true)}>
          <span>
            <Plus size={20} />
          </span>
          <b>Crear proyecto</b>
          <small>Empieza una nueva idea</small>
        </button>
      </div>
      {show && (
        <div className="modal-backdrop">
          <form
            className="modal"
            onSubmit={async (e) => {
              e.preventDefault();
              const f = new FormData(e.currentTarget);
              const created = await onCreate({
                name: f.get("name"),
                course: f.get("course") || "Personal",
                progress: 0,
                color: "violet",
                due: "Por definir",
                steps: "0 de 1 etapas",
              });
              if (created) setShow(false);
            }}
          >
            <div className="modal-head">
              <div>
                <span className="eyebrow">NUEVA META</span>
                <h2>Crear proyecto</h2>
              </div>
              <IconButton label="Cerrar" onClick={() => setShow(false)}>
                <X size={19} />
              </IconButton>
            </div>
            <label className="field-label">
              Nombre
              <input name="name" required placeholder="Nombre del proyecto" />
            </label>
            <label className="field-label">
              Materia
              <input name="course" placeholder="Materia o área" />
            </label>
            <div className="modal-actions">
              <button
                type="button"
                className="button secondary"
                onClick={() => setShow(false)}
              >
                Cancelar
              </button>
              <button className="button primary">
                <Plus size={17} /> Crear proyecto
              </button>
            </div>
          </form>
        </div>
      )}
    </>
  );
}
function Assistant({ messages, input, setInput, onSend, sending, endRef }) {
  return (
    <section className="assistant-panel">
      <div className="assistant-top">
        <div className="assistant-mark">
          <MessageCircle size={20} />
        </div>
        <div>
          <b>Nexus Study</b>
          <span>
            <i />{" "}
            {sending
              ? "Conectando con Nexus…"
              : "Asistente listo para ayudarte"}
          </span>
        </div>
        <button
          className="button secondary small-button"
          onClick={() => setInput("Ayúdame a crear un plan de estudio")}
        >
          Crear plan de estudio
        </button>
      </div>
      <div className="chat-messages">
        {messages.map((m, i) => (
          <div className={`message ${m.role}`} key={i}>
            <div className="message-avatar">
              {m.role === "assistant" ? (
                <MessageCircle size={15} />
              ) : (
                <span>M</span>
              )}
            </div>
            <div className="message-bubble">{m.text}</div>
          </div>
        ))}
        <div ref={endRef} />
      </div>
      <div className="prompt-chips">
        {[
          "Explícame un concepto",
          "Crea un plan de estudio",
          "Resume un documento",
        ].map((p) => (
          <button key={p} onClick={() => setInput(p)}>
            {p}
            <ArrowUpRight size={13} />
          </button>
        ))}
      </div>
      <form className="chat-input" onSubmit={onSend}>
        <input
          placeholder="Escribe tu pregunta..."
          value={input}
          onChange={(e) => setInput(e.target.value)}
        />
        <button
          type="submit"
          disabled={!input.trim() || sending}
          aria-label="Enviar"
        >
          <Send size={17} />
        </button>
      </form>
      <small className="assistant-footnote">
        La IA puede cometer errores. Verifica la información importante.
      </small>
    </section>
  );
}
function Documents({ files, fileRef, onUpload, onDelete, onAsk }) {
  return (
    <>
      <PageHeading
        eyebrow="TUS MATERIALES DE ESTUDIO"
        title="Documentos"
        subtitle="Carga tus lecturas y consúltalas con tu asistente IA."
        action={
          <button
            className="button primary"
            onClick={() => fileRef.current?.click()}
          >
            <Upload size={17} /> Subir PDF
          </button>
        }
      />
      <input
        ref={fileRef}
        type="file"
        accept="application/pdf"
        hidden
        onChange={onUpload}
      />
      <button className="upload-zone" onClick={() => fileRef.current?.click()}>
        <span className="upload-icon">
          <Upload size={21} />
        </span>
        <b>Arrastra tus PDF aquí</b>
        <small>
          o selecciona un archivo desde tu dispositivo · Máximo 20 MB
        </small>
        <span className="button secondary small-button">
          Seleccionar archivo
        </span>
      </button>
      <div className="section-title">
        <div>
          <h2>Biblioteca</h2>
          <p>{files.length} documentos</p>
        </div>
        <button className="button secondary small-button">
          <Filter size={15} /> Recientes
        </button>
      </div>
      {files.length ? (
        <div className="documents-grid">
          {files.map((f) => (
            <article className="panel document-card" key={f.id}>
              <div className="pdf-icon">
                <FileText size={22} />
              </div>
              <button
                className="more-dots"
                aria-label={`Eliminar ${f.name}`}
                onClick={() => onDelete(f.id)}
              >
                ×
              </button>
              <b>{f.name}</b>
              <span>
                {f.size} MB <i>·</i> {f.pages} páginas
              </span>
              <small>Añadido {f.added}</small>
              <button
                className="button secondary small-button"
                onClick={() => onAsk(f)}
              >
                <MessageCircle size={15} /> Consultar con IA
              </button>
            </article>
          ))}
        </div>
      ) : (
        <div className="panel empty-docs">
          <div className="empty-doc-icon">
            <BookOpen size={23} />
          </div>
          <b>Aún no hay documentos</b>
          <p>Sube apuntes, libros o lecturas en PDF para empezar.</p>
          <button
            className="button secondary"
            onClick={() => fileRef.current?.click()}
          >
            <Upload size={16} /> Subir primer documento
          </button>
        </div>
      )}
    </>
  );
}
export default App;
