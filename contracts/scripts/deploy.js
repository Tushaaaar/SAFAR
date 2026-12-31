import fs from 'node:fs';

const RPC = process.env.BLOCKCHAIN_RPC_URL || 'http://127.0.0.1:8545';
const DEPLOYER = '0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266';
const EXPECTED = '0x5FbDB2315678afecb367f032d93F642f64180aa3';

async function rpc(method, params = []) {
  const res = await fetch(RPC, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ jsonrpc: '2.0', id: 1, method, params }),
  });
  const json = await res.json();
  if (json.error) {
    throw new Error(json.error.message || JSON.stringify(json.error));
  }
  return json.result;
}

const existing = await rpc('eth_getCode', [EXPECTED, 'latest']);
if (existing && existing !== '0x') {
  console.log('TouristIdRegistry already deployed at', EXPECTED);
} else {
  const artifactUrl = new URL('../artifacts/contracts/TouristIdRegistry.sol/TouristIdRegistry.json', import.meta.url);
  const artifact = JSON.parse(fs.readFileSync(artifactUrl, 'utf8'));
  const txHash = await rpc('eth_sendTransaction', [
    { from: DEPLOYER, data: artifact.bytecode, gas: '0x1E8480' },
  ]);
  const receipt = await rpc('eth_getTransactionReceipt', [txHash]);
  console.log('Deployed TouristIdRegistry at', receipt.contractAddress, '(tx:', txHash, ')');
}
