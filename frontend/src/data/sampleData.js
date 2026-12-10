// Sample data for features the backend does not serve yet.
// Remove entries here as the matching endpoints are added.

const inDays = (d) => new Date(Date.now() + d * 86400000).toISOString();

// Drive id 1 matches the drive seeded by the backend, so applying to it hits the real API.
export const SAMPLE_DRIVES = [
  {
    id: 1,
    companyName: 'Acme Technologies',
    jobTitle: 'Software Engineer Intern',
    jobDescription: 'Summer internship for final-year students.',
    requiredTechStacks: '["Java", "Spring Boot", "SQL"]',
    minimumScore: 60,
    applicationDeadline: inDays(30),
    active: true,
  },
  {
    id: 1001,
    companyName: 'Nimbus Cloud',
    jobTitle: 'Associate Cloud Engineer',
    jobDescription: 'Work on infrastructure automation and internal developer tooling.',
    requiredTechStacks: '["Python", "AWS", "Linux"]',
    minimumScore: 75,
    applicationDeadline: inDays(14),
    active: true,
    sample: true,
  },
  {
    id: 1002,
    companyName: 'Pixel Labs',
    jobTitle: 'Frontend Developer',
    jobDescription: 'Build product UI in React with a small design-led team.',
    requiredTechStacks: '["JavaScript", "React", "CSS"]',
    minimumScore: 50,
    applicationDeadline: inDays(7),
    active: true,
    sample: true,
  },
  {
    id: 1003,
    companyName: 'DataForge Analytics',
    jobTitle: 'Data Analyst Trainee',
    jobDescription: 'SQL-heavy analytics role supporting the business intelligence team.',
    requiredTechStacks: '["SQL", "Excel", "Python"]',
    minimumScore: 65,
    applicationDeadline: inDays(-2),
    active: true,
    sample: true,
  },
];

// Every language now executes for real (Judge0, via the execution service), so there is
// no client-side-only vs. needs-the-backend distinction left to track here.
export const LANGUAGES = [
  { id: 'javascript', label: 'JavaScript' },
  { id: 'python', label: 'Python' },
  { id: 'java', label: 'Java' },
  { id: 'cpp', label: 'C++' },
];

export function starterCode(language, problem) {
  const inputHint = problem?.inputFormat ? `Input: ${problem.inputFormat}` : 'Read the input described above.';
  const outputHint = problem?.outputFormat ? `Output: ${problem.outputFormat}` : 'Print the expected output.';
  switch (language) {
    case 'javascript':
      return `/**\n * ${problem?.title ?? 'Solution'}\n * ${inputHint}\n * ${outputHint}\n */\nconst data = require('fs').readFileSync(0, 'utf8').trim().split(/\\s+/);\n// your code here\n`;
    case 'python':
      return `# ${problem?.title ?? 'Solution'}\n# ${inputHint}\n# ${outputHint}\nimport sys\ndata = sys.stdin.read().split()\n# your code here\n`;
    case 'java':
      return `// ${problem?.title ?? 'Solution'}\n// ${inputHint}\n// ${outputHint}\nimport java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // your code here\n    }\n}\n`;
    case 'cpp':
      return `// ${problem?.title ?? 'Solution'}\n// ${inputHint}\n// ${outputHint}\n#include <bits/stdc++.h>\nusing namespace std;\n\nint main() {\n    // your code here\n    return 0;\n}\n`;
    default:
      return '';
  }
}

export function parseTestCases(problem) {
  try {
    const parsed = JSON.parse(problem?.testCasesJson || '{}');
    return Array.isArray(parsed) ? parsed : parsed.testCases || [];
  } catch {
    return [];
  }
}
