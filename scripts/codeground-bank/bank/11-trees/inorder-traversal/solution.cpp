void walk(TreeNode* n, vector<int>& out) {
    if (!n) return;
    walk(n->left, out);
    out.push_back(n->val);
    walk(n->right, out);
}

vector<int> solve(TreeNode* root) {
    vector<int> out;
    walk(root, out);
    return out;
}
