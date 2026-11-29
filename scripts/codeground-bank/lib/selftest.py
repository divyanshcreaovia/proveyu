#!/usr/bin/env python3
"""
Checks the starters themselves: for every return type (and the answer orders) the same solution written in all four languages
must print exactly the same answers, on awkward inputs (negative numbers, empty lists, empty trees, spaces in strings).
    python3 scripts/codeground-bank/lib/selftest.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from lib import harness, judge  # noqa: E402

ARGS = [dict(name="nums", type="int[]"), dict(name="s", type="string"), dict(name="words", type="string[]"),
        dict(name="grid", type="int[][]"), dict(name="root", type="TreeNode"), dict(name="head", type="ListNode")]
INPUTS = [
    "3 -1 2\nhello world\nb a c\n2\n1 2\n3 4 5\n1 2 3 null 4\n5 6 7",
    "\n\n\n0\n\n",
    "-2147483648 2147483647\n  spaced  \nzz\n1\n\n0 -1 null null 2\n-5",
    "7\nx\nq w e r t y\n3\n9\n8 7\n6 5 4\n1\n1 2 3 4 5 6 7 8 9 10",
]

SOL = {
    "int": {
        "python": "import math\ndef solve(nums, s, words, grid, root, head):\n    return int(math.fmod(sum(nums), 1000)) + len(s)\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return nums.reduce((a, b) => a + b, 0) % 1000 + s.length; }\n",
        "java": "static int solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    long t = 0; for (int x : nums) t += x; return (int) (t % 1000) + s.length();\n}\n",
        "cpp": "int solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    long long t = 0; for (int x : nums) t += x; return (int) (t % 1000) + (int) s.size();\n}\n",
    },
    "long": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return sum(nums) * 1000003\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return nums.reduce((a, b) => a + b, 0) * 1000003; }\n",
        "java": "static long solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    long t = 0; for (int x : nums) t += x; return t * 1000003L;\n}\n",
        "cpp": "long long solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    long long t = 0; for (int x : nums) t += x; return t * 1000003LL;\n}\n",
    },
    "double": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return sum(nums) / 4 if nums else 0.0\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return nums.length ? nums.reduce((a, b) => a + b, 0) / 4 : 0; }\n",
        "java": "static double solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    long t = 0; for (int x : nums) t += x; return t / 4.0;\n}\n",
        "cpp": "double solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    long long t = 0; for (int x : nums) t += x; return t / 4.0;\n}\n",
    },
    "bool": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return len(nums) % 2 == 0\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return nums.length % 2 === 0; }\n",
        "java": "static boolean solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) { return nums.length % 2 == 0; }\n",
        "cpp": "bool solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) { return nums.size() % 2 == 0; }\n",
    },
    "string": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return s[::-1] + '|' + str(len(words))\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return s.split('').reverse().join('') + '|' + words.length; }\n",
        "java": "static String solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) { return new StringBuilder(s).reverse().toString() + \"|\" + words.length; }\n",
        "cpp": "string solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) { string r(s.rbegin(), s.rend()); return r + \"|\" + to_string(words.size()); }\n",
    },
    "int[]": {
        "python": "def solve(nums, s, words, grid, root, head):\n    out = []\n    while head:\n        out.append(head.val)\n        head = head.next\n    return out[::-1] + nums\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { const out = []; while (head) { out.push(head.val); head = head.next; } return out.reverse().concat(nums); }\n",
        "java": "static int[] solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    List<Integer> out = new ArrayList<>(); for (; head != null; head = head.next) out.add(0, head.val); for (int x : nums) out.add(x);\n    int[] r = new int[out.size()]; for (int i = 0; i < r.length; i++) r[i] = out.get(i); return r;\n}\n",
        "cpp": "vector<int> solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    vector<int> out; for (; head; head = head->next) out.insert(out.begin(), head->val); for (int x : nums) out.push_back(x); return out;\n}\n",
    },
    "string[]": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return words[::-1]\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return words.slice().reverse(); }\n",
        "java": "static String[] solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) { String[] r = new String[words.length]; for (int i = 0; i < r.length; i++) r[i] = words[words.length - 1 - i]; return r; }\n",
        "cpp": "vector<string> solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) { return vector<string>(words.rbegin(), words.rend()); }\n",
    },
    "int[][]": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return [r[::-1] for r in grid[::-1]] + [nums]\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return grid.slice().reverse().map(r => r.slice().reverse()).concat([nums]); }\n",
        "java": "static int[][] solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    int[][] r = new int[grid.length + 1][];\n    for (int i = 0; i < grid.length; i++) { int[] g = grid[grid.length - 1 - i]; r[i] = new int[g.length]; for (int j = 0; j < g.length; j++) r[i][j] = g[g.length - 1 - j]; }\n    r[grid.length] = nums; return r;\n}\n",
        "cpp": "vector<vector<int>> solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    vector<vector<int>> r(grid.rbegin(), grid.rend()); for (auto& x : r) reverse(x.begin(), x.end()); r.push_back(nums); return r;\n}\n",
    },
    "string[][]": {
        "python": "def solve(nums, s, words, grid, root, head):\n    return [words[::-1], ['n%d' % x for x in nums]]\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { return [words.slice().reverse(), nums.map(x => 'n' + x)]; }\n",
        "java": "static String[][] solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) {\n    String[] a = new String[words.length]; for (int i = 0; i < a.length; i++) a[i] = words[words.length - 1 - i];\n    String[] b = new String[nums.length]; for (int i = 0; i < b.length; i++) b[i] = \"n\" + nums[i];\n    return new String[][] {a, b};\n}\n",
        "cpp": "vector<vector<string>> solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) {\n    vector<string> a(words.rbegin(), words.rend()), b; for (int x : nums) b.push_back(\"n\" + to_string(x)); return {a, b};\n}\n",
    },
    "ListNode": {
        "python": "def solve(nums, s, words, grid, root, head):\n    prev = None\n    while head:\n        head.next, prev, head = prev, head, head.next\n    return prev\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { let prev = null; while (head) { const n = head.next; head.next = prev; prev = head; head = n; } return prev; }\n",
        "java": "static ListNode solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) { ListNode prev = null; while (head != null) { ListNode n = head.next; head.next = prev; prev = head; head = n; } return prev; }\n",
        "cpp": "ListNode* solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) { ListNode* prev = nullptr; while (head) { ListNode* n = head->next; head->next = prev; prev = head; head = n; } return prev; }\n",
    },
    "TreeNode": {
        "python": "def solve(nums, s, words, grid, root, head):\n    if root:\n        root.left, root.right = root.right, root.left\n    return root\n",
        "javascript": "function solve(nums, s, words, grid, root, head) { if (root) { const t = root.left; root.left = root.right; root.right = t; } return root; }\n",
        "java": "static TreeNode solve(int[] nums, String s, String[] words, int[][] grid, TreeNode root, ListNode head) { if (root != null) { TreeNode t = root.left; root.left = root.right; root.right = t; } return root; }\n",
        "cpp": "TreeNode* solve(vector<int>& nums, string s, vector<string>& words, vector<vector<int>>& grid, TreeNode* root, ListNode* head) { if (root) swap(root->left, root->right); return root; }\n",
    },
}


def main():
    tests = [dict(input=i) for i in INPUTS]
    failures = 0
    cases = [(ret, None) for ret in SOL] + [("int[]", "any"), ("string[]", "any"), ("int[][]", "any"), ("int[][]", "deep"),
                                            ("string[][]", "any"), ("string[][]", "deep")]
    for ret, order in cases:
        outs = {}
        for lang in harness.LANGUAGES:
            prog = judge.Program(lang, harness.program(lang, ARGS, ret, False, order, SOL[ret][lang]))
            try:
                if prog.error:
                    print("COMPILE %s %s %s\n%s" % (ret, order, lang, prog.error[:1500]))
                    failures += 1
                    continue
                res, _ = judge.judge(prog, tests, 1000)
            finally:
                prog.close()
            outs[lang] = [r["answer"] if r["status"] == "OK" else "<%s %s>" % (r["status"], (r["error"] or "")[-300:]) for r in res]
        base = outs.get("cpp")
        for lang, o in outs.items():
            if o != base:
                failures += 1
                print("DIFF %s order=%s %s\n  cpp: %r\n  %s: %r" % (ret, order, lang, base, lang, o))
        print("%-10s %-5s %s" % (ret, order or "", "same in all languages" if all(o == base for o in outs.values()) else "DIFFERENT"))
    # the starters, empty, on the same inputs
    for ret in SOL:
        for lang, code in harness.starters(ARGS, ret).items():
            prog = judge.Program(lang, code)
            try:
                res, _ = judge.judge(prog, tests, 1000) if not prog.error else ([dict(status="COMPILE", error=prog.error)], None)
            finally:
                prog.close()
            if any(r["status"] != "OK" for r in res):
                failures += 1
                print("EMPTY STARTER %s %s: %s" % (ret, lang, [(r["status"], (r.get("error") or "")[-300:]) for r in res if r["status"] != "OK"][:1]))
    print("failures:", failures)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
