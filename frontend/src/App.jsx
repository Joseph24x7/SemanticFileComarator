import { useState, useMemo } from 'react';
import './App.css';

function App() {
  const [folder1, setFolder1] = useState('');
  const [folder2, setFolder2] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [results, setResults] = useState(null);
  const [currentFilter, setCurrentFilter] = useState('all');
  const [searchTerm, setSearchTerm] = useState('');
  const [sortBy, setSortBy] = useState('name');
  const [sortOrder, setSortOrder] = useState('asc');

  const compareFiles = async () => {
    if (!folder1 || !folder2) {
      alert('Please enter both folder paths');
      return;
    }

    setLoading(true);
    setError(null);
    setResults(null);
    setSearchTerm('');

    try {
      const response = await fetch('/api/compare/folders', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Accept': 'application/json'
        },
        body: JSON.stringify({
          folder1Path: folder1,
          folder2Path: folder2
        })
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(data.message || 'Failed to compare folders. Please check the folder paths.');
      }

      setResults(data);
      setCurrentFilter('all');
    } catch (err) {
      setError(err.message);
      console.error('Comparison error:', err);
    } finally {
      setLoading(false);
    }
  };

  const getFilteredAndSortedResults = useMemo(() => {
    if (!results?.results) return [];

    let filtered = results.results;

    // Apply filter
    if (currentFilter !== 'all') {
      filtered = filtered.filter(r => {
        if (currentFilter === 'MISSING') {
          return r.status === 'MISSING_IN_FOLDER1' || r.status === 'MISSING_IN_FOLDER2';
        }
        return r.status === currentFilter;
      });
    }

    // Apply search
    if (searchTerm) {
      const term = searchTerm.toLowerCase();
      filtered = filtered.filter(r => r.fileName.toLowerCase().includes(term));
    }

    // Apply sorting
    filtered.sort((a, b) => {
      let aVal = a[sortBy] || '';
      let bVal = b[sortBy] || '';

      if (sortBy === 'name') {
        aVal = a.fileName.toLowerCase();
        bVal = b.fileName.toLowerCase();
      }

      if (aVal < bVal) return sortOrder === 'asc' ? -1 : 1;
      if (aVal > bVal) return sortOrder === 'asc' ? 1 : -1;
      return 0;
    });

    return filtered;
  }, [results, currentFilter, searchTerm, sortBy, sortOrder]);

  return (
    <div className="container">
      <div className="header">
        <h1>📂 File Comparator</h1>
        <p>Compare JSON and XML files across two folders with intelligent field-order detection</p>
      </div>

      <div className="content">
        <div className="input-section">
          <div className="input-row">
            <div className="input-group">
              <label htmlFor="folder1">📁 Folder 1 Path:</label>
              <input
                type="text"
                id="folder1"
                placeholder="e.g., /home/user/folder1 or C:\Users\user\folder1"
                value={folder1}
                onChange={(e) => setFolder1(e.target.value)}
              />
            </div>

            <div className="input-group">
              <label htmlFor="folder2">📁 Folder 2 Path:</label>
              <input
                type="text"
                id="folder2"
                placeholder="e.g., /home/user/folder2 or C:\Users\user\folder2"
                value={folder2}
                onChange={(e) => setFolder2(e.target.value)}
              />
            </div>
          </div>

          <button className="btn btn-primary" onClick={compareFiles} disabled={loading}>
            {loading ? '⏳ Comparing...' : '🔍 Compare Folders'}
          </button>
        </div>

        {loading && (
          <div className="loading active">
            <div className="spinner"></div>
            <p>Comparing files... Please wait</p>
          </div>
        )}

        {error && (
          <div className="error-banner">
            <span>❌ Error:</span> {error}
          </div>
        )}

        {results && (
          <div className="results active">
            <SummaryCards results={results} />
            <FilterSection
              currentFilter={currentFilter}
              onFilterChange={setCurrentFilter}
              results={results}
            />
            <SearchAndSortBar
              searchTerm={searchTerm}
              onSearchChange={setSearchTerm}
              sortBy={sortBy}
              onSortChange={setSortBy}
              sortOrder={sortOrder}
              onSortOrderChange={setSortOrder}
              totalShowing={getFilteredAndSortedResults.length}
              totalFiles={results.totalFiles}
            />
            <FileList results={getFilteredAndSortedResults} />
          </div>
        )}
      </div>
    </div>
  );
}

function SummaryCards({ results }) {
  const successRate = results.totalFiles > 0
    ? Math.round((results.identicalFiles / results.totalFiles) * 100)
    : 0;

  return (
    <div className="summary">
      <div className="summary-card info">
        <div className="icon">📊</div>
        <div className="number">{results.totalFiles}</div>
        <div className="label">Total Files</div>
      </div>
      <div className="summary-card success">
        <div className="icon">✅</div>
        <div className="number">{results.identicalFiles}</div>
        <div className="label">Identical</div>
        <div className="percent">{successRate}%</div>
      </div>
      <div className="summary-card warning">
        <div className="icon">⚠️</div>
        <div className="number">{results.differentFiles}</div>
        <div className="label">Different</div>
      </div>
      <div className="summary-card error">
        <div className="icon">❌</div>
        <div className="number">{results.missingFiles}</div>
        <div className="label">Missing Files</div>
      </div>
      {results.errorFiles > 0 && (
        <div className="summary-card error-card">
          <div className="icon">⚡</div>
          <div className="number">{results.errorFiles}</div>
          <div className="label">Errors</div>
        </div>
      )}
    </div>
  );
}

function FilterSection({ currentFilter, onFilterChange, results }) {
  const filters = [
    { key: 'all', label: 'All', count: results.totalFiles },
    { key: 'IDENTICAL', label: 'Identical', count: results.identicalFiles },
    { key: 'DIFFERENT', label: 'Different', count: results.differentFiles },
    { key: 'MISSING', label: 'Missing', count: results.missingFiles },
  ];

  if (results.errorFiles > 0) {
    filters.push({ key: 'ERROR', label: 'Errors', count: results.errorFiles });
  }

  return (
    <div className="filter-section">
      <span className="filter-label">Filter by status:</span>
      {filters.map(filter => (
        <button
          key={filter.key}
          className={`filter-btn ${currentFilter === filter.key ? 'active' : ''}`}
          onClick={() => onFilterChange(filter.key)}
        >
          {filter.label}
          <span className="count">({filter.count})</span>
        </button>
      ))}
    </div>
  );
}

function SearchAndSortBar({ searchTerm, onSearchChange, sortBy, onSortChange, sortOrder, onSortOrderChange, totalShowing, totalFiles }) {
  return (
    <div className="search-sort-bar">
      <div className="search-box">
        <span>🔎</span>
        <input
          type="text"
          placeholder="Search files by name..."
          value={searchTerm}
          onChange={(e) => onSearchChange(e.target.value)}
        />
      </div>

      <div className="sort-controls">
        <select value={sortBy} onChange={(e) => onSortChange(e.target.value)} className="sort-select">
          <option value="name">Sort by: Name</option>
          <option value="status">Sort by: Status</option>
        </select>

        <button
          className="sort-order-btn"
          onClick={() => onSortOrderChange(sortOrder === 'asc' ? 'desc' : 'asc')}
          title={`Sort ${sortOrder === 'asc' ? 'descending' : 'ascending'}`}
        >
          {sortOrder === 'asc' ? '↑ A-Z' : '↓ Z-A'}
        </button>
      </div>

      <div className="results-count">
        Showing <strong>{totalShowing}</strong> of <strong>{totalFiles}</strong> files
      </div>
    </div>
  );
}

function FileList({ results }) {
  if (results.length === 0) {
    return <div className="no-results">📋 No files match your criteria</div>;
  }

  return (
    <div className="file-list">
      <div className="file-list-header">
        <div className="col-name">File Name</div>
        <div className="col-status">Status</div>
        <div className="col-details">Details</div>
      </div>
      {results.map((file) => (
        <FileItem key={file.fileName} file={file} />
      ))}
    </div>
  );
}

function FileItem({ file }) {
  const [expanded, setExpanded] = useState(false);
  const statusClass = file.status.toLowerCase().replace(/_/g, '-');
  const statusLabel = file.status.replace(/_/g, ' ');
  const hasDetails = file.differences?.length > 0 || file.errorMessage;

  return (
    <div className="file-item" data-status={file.status}>
      <div className="file-item-header" onClick={() => hasDetails && setExpanded(!expanded)}>
        <div className="col-name">
          {hasDetails && <span className="expand-icon">{expanded ? '▼' : '▶'}</span>}
          <span className="file-icon">📄</span>
          <span className="file-name">{file.fileName}</span>
        </div>
        <div className="col-status">
          <span className={`status-badge ${statusClass}`}>{statusLabel}</span>
        </div>
        <div className="col-details">
          {file.differences?.length > 0 && (
            <span className="details-badge">{file.differences.length} differences</span>
          )}
          {file.errorMessage && (
            <span className="error-badge">Error</span>
          )}
        </div>
      </div>

      {expanded && hasDetails && (
        <div className="file-item-details">
          {file.differences && file.differences.length > 0 && (
            <div className="differences">
              <h4>📝 Differences ({file.differences.length})</h4>
              <ul>
                {file.differences.map((diff, idx) => (
                  <li key={idx}>
                    <code>{diff}</code>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {file.errorMessage && (
            <div className="error-message">
              <strong>Error:</strong> {file.errorMessage}
            </div>
          )}
        </div>
      )}
    </div>
  );
}

export default App;

