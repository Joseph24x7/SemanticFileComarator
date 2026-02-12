# File Comparator Frontend - React + Vite

This is the React + Vite frontend for the File Comparator application.

## Project Structure

```
frontend/
├── src/
│   ├── App.jsx           # Main React component
│   ├── App.css           # Application styles
│   ├── main.jsx          # Entry point
│   └── index.css         # Global styles
├── public/               # Static assets (optional)
├── index.html            # HTML template
├── vite.config.js        # Vite configuration
├── package.json          # Dependencies and scripts
└── .gitignore           # Git ignore rules
```

## Build Process

The Maven pom.xml automatically:
1. Downloads Node.js and npm
2. Installs dependencies (`npm install`)
3. Builds the React app (`npm run build`)
4. Copies the built files to `src/main/resources/static/`

This allows the backend to serve the React app from a single port.

## Development

### Local Development (Two Terminals)

**Terminal 1 - Backend:**
```bash
cd <project-root>
mvn spring-boot:run
```

**Terminal 2 - Frontend:**
```bash
cd frontend
npm install
npm run dev
```

The frontend will run on `http://localhost:5173` with automatic proxy to the backend API at `http://localhost:8080`.

### Production Build

```bash
cd <project-root>
mvn clean package
java -jar target/FileComparator.jar
```

Both frontend and backend will run on `http://localhost:8080`

## Dependencies

- **React 18.2.0** - UI library
- **Vite 5.0.0** - Build tool and dev server
- **@vitejs/plugin-react** - React support for Vite

## Scripts

- `npm run dev` - Start dev server with hot reload
- `npm run build` - Build for production
- `npm run preview` - Preview production build locally

