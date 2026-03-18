import React, { useState } from 'react';
import { vulnerabilityAPI } from '../api/endpoints';
import { Upload, AlertCircle, CheckCircle, Loader } from 'lucide-react';

interface Dependency {
  groupId: string;
  artifactId: string;
  version: string;
}

export const Scan: React.FC = () => {
  const [file, setFile] = useState<File | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);
  const [dependencies, setDependencies] = useState<Dependency[]>([]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const selectedFile = e.target.files?.[0];
    if (selectedFile) {
      setFile(selectedFile);
      setError('');
      setSuccess(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!file) {
      setError('Please select a POM file');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const response = await vulnerabilityAPI.scanPom(file);
      setDependencies(response.data);
      setSuccess(true);
      setFile(null);
    } catch (err: any) {
      setError(
        err.response?.data?.message ||
          'Failed to scan POM file. Make sure it is a valid Maven pom.xml'
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-gray-50 py-8">
      <div className="container mx-auto px-4 max-w-3xl">
        <h1 className="text-4xl font-bold text-gray-800 mb-8">Scan POM File</h1>

        {/* Upload Section */}
        <div className="bg-white rounded-lg shadow-md p-8 mb-8">
          <form onSubmit={handleSubmit}>
            <div className="mb-6">
              <label className="block text-sm font-semibold mb-4">
                Upload Maven pom.xml
              </label>
              <div className="flex items-center justify-center w-full">
                <label className="flex flex-col items-center justify-center w-full h-32 border-2 border-dashed border-blue-300 rounded-lg cursor-pointer hover:bg-blue-50 transition">
                  <div className="flex flex-col items-center justify-center pt-5 pb-6">
                    <Upload size={32} className="text-blue-600 mb-2" />
                    <p className="text-sm font-semibold text-gray-700">
                      Click to upload or drag and drop
                    </p>
                    <p className="text-xs text-gray-500">
                      XML (pom.xml files only)
                    </p>
                  </div>
                  <input
                    type="file"
                    className="hidden"
                    accept=".xml,.pom"
                    onChange={handleFileChange}
                  />
                </label>
              </div>
              {file && (
                <p className="mt-2 text-sm text-green-600 font-semibold">
                  ✓ {file.name}
                </p>
              )}
            </div>

            {error && (
              <div className="mb-4 p-4 bg-red-100 border border-red-400 text-red-700 rounded-lg flex items-center gap-2">
                <AlertCircle size={20} />
                {error}
              </div>
            )}

            {success && (
              <div className="mb-4 p-4 bg-green-100 border border-green-400 text-green-700 rounded-lg flex items-center gap-2">
                <CheckCircle size={20} />
                POM file scanned successfully! {dependencies.length} dependencies found.
              </div>
            )}

            <button
              type="submit"
              disabled={!file || loading}
              className="w-full bg-blue-600 text-white font-semibold py-3 rounded-lg hover:bg-blue-700 transition disabled:opacity-50 disabled:cursor-not-allowed flex items-center justify-center gap-2"
            >
              {loading ? (
                <>
                  <Loader className="animate-spin" size={20} />
                  Scanning...
                </>
              ) : (
                'Scan POM File'
              )}
            </button>
          </form>
        </div>

        {/* Results Section */}
        {dependencies.length > 0 && (
          <div className="bg-white rounded-lg shadow-md p-8">
            <h2 className="text-2xl font-bold text-gray-800 mb-4">
              Dependencies Found ({dependencies.length})
            </h2>
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="bg-gray-100 border-b">
                  <tr>
                    <th className="px-4 py-3 text-left font-semibold">
                      Group ID
                    </th>
                    <th className="px-4 py-3 text-left font-semibold">
                      Artifact ID
                    </th>
                    <th className="px-4 py-3 text-left font-semibold">
                      Version
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {dependencies.map((dep, idx) => (
                    <tr key={idx} className="border-b hover:bg-gray-50">
                      <td className="px-4 py-3 text-gray-700">{dep.groupId}</td>
                      <td className="px-4 py-3 text-gray-700">{dep.artifactId}</td>
                      <td className="px-4 py-3 font-mono text-sm text-gray-600">
                        {dep.version}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-4 p-4 bg-blue-50 border border-blue-200 rounded-lg">
              <p className="text-sm text-blue-700">
                💡 <strong>Next Step:</strong> You can now check these
                dependencies for vulnerabilities using the CVE Search feature.
              </p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

