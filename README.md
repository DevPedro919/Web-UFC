# UFC Analytics

Fundação inicial da plataforma UFC Analytics.

## Estrutura
- `backend/` — API Spring Boot (Java 21, Maven)
- `frontend/` — Aplicação Angular (standalone)

## Pré-requisitos
- Node.js + npm
- JDK 21 (o projeto foi validado com `ms-21.0.10`)

## Rodando o backend
```powershell
cd backend
$env:JAVA_HOME="C:\Users\Usuario\.jdks\ms-21.0.10"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd spring-boot:run
```
API: `http://localhost:8080` (health: `/api/health`, módulos: `/api/modules`)

## Rodando o frontend
```powershell
cd frontend
npm install
npm start
```
App: `http://localhost:4200`

## Estado atual (etapa 1)
- Layout global (topbar + área de conteúdo) e identidade visual
- Sidebar minimizável/expansível com navegação
- Página inicial (Dashboard) com listagem de módulos
- Página `Criador de Cards` criada e acessível, **sem funcionalidades internas** (placeholder)
- Backend com endpoints base e estrutura modular (`modules/cardcreator`) preparada para expansão
