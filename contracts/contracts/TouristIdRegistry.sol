// SPDX-License-Identifier: MIT
pragma solidity 0.8.36;

/// @title TouristIdRegistry
/// @notice Zero-PII on-chain registry storing cryptographic hashes of SAFAR Digital Tourist IDs.
contract TouristIdRegistry {
    address public owner;

    struct IdRecord {
        bytes32 recordHash;
        uint64 issuedAt;
        uint64 expiresAt;
        bool revoked;
        bool exists;
    }

    mapping(bytes32 => IdRecord) private records;

    event IdRegistered(bytes32 indexed idHash, bytes32 indexed recordHash, uint64 expiresAt, uint64 issuedAt);
    event IdRevoked(bytes32 indexed idHash, uint64 revokedAt);
    event OwnershipTransferred(address indexed previousOwner, address indexed newOwner);

    error NotOwner();
    error ZeroAddress();
    error InvalidHash();
    error InvalidExpiry();
    error AlreadyRegistered();
    error NotRegistered();
    error AlreadyRevoked();

    modifier onlyOwner() {
        if (msg.sender != owner) revert NotOwner();
        _;
    }

    constructor() {
        owner = msg.sender;
    }

    function transferOwnership(address newOwner) external onlyOwner {
        if (newOwner == address(0)) revert ZeroAddress();
        address prev = owner;
        owner = newOwner;
        emit OwnershipTransferred(prev, newOwner);
    }

    function registerId(bytes32 idHash, bytes32 recordHash, uint64 expiresAt) external onlyOwner {
        if (idHash == bytes32(0) || recordHash == bytes32(0)) revert InvalidHash();
        if (expiresAt <= block.timestamp) revert InvalidExpiry();
        if (records[idHash].exists) revert AlreadyRegistered();

        uint64 issuedAt = uint64(block.timestamp);
        records[idHash] = IdRecord({
            recordHash: recordHash,
            issuedAt: issuedAt,
            expiresAt: expiresAt,
            revoked: false,
            exists: true
        });

        emit IdRegistered(idHash, recordHash, expiresAt, issuedAt);
    }

    function revokeId(bytes32 idHash) external onlyOwner {
        IdRecord storage rec = records[idHash];
        if (!rec.exists) revert NotRegistered();
        if (rec.revoked) revert AlreadyRevoked();

        rec.revoked = true;
        emit IdRevoked(idHash, uint64(block.timestamp));
    }

    function verifyId(bytes32 idHash, bytes32 expectedRecordHash)
        external
        view
        returns (
            bool exists,
            bool hashMatches,
            bool active,
            bool revoked,
            uint64 issuedAt,
            uint64 expiresAt,
            bytes32 storedRecordHash
        )
    {
        IdRecord memory rec = records[idHash];
        exists = rec.exists;
        storedRecordHash = rec.recordHash;
        revoked = rec.revoked;
        issuedAt = rec.issuedAt;
        expiresAt = rec.expiresAt;
        hashMatches = rec.exists && (rec.recordHash == expectedRecordHash);
        active = rec.exists && !rec.revoked && (rec.expiresAt > block.timestamp);
    }
}
