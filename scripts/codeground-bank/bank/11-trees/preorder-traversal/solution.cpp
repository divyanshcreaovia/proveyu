void walk(TreeNode* n, vector<int>& out) {
    if (!n) return;
    out.push_back(n->val);
    walk(n->left, out);
    walk(n->right, out);
}

vector<int> solve(TreeNode* root) {
    vector<int> out;
    walk(root, out);
    return out;
}
