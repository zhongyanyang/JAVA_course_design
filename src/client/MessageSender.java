package client;

import java.net.Socket;
import info.*;
import io.IOStream;
import java.util.ArrayList;
import java.util.List;
import java.io.File;

/*
    消息发送器，负责向服务器发送各类消息
*/
public class MessageSender {
    private volatile Socket socket;

    public MessageSender(Socket socket) { this.socket = socket; }

    /** Reauthentication is required after disconnecting. */
    private boolean ensureConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }
    
    /*
        发送登录请求
    */
    public boolean sendLoginRequest(String username, String password) {
        if (!ensureConnected()) {
            return false;
        }
        
        Login_info loginInfo = new Login_info();
        loginInfo.setUserName(username);
        loginInfo.setPassword(password);
        loginInfo.setLoginSuccessFlag(false);
        
        encap_info info = new encap_info();
        info.set_type(3);
        info.set_login_info(loginInfo);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /**
     * 发送注册请求
     */
    public boolean sendRegisterRequest(String username, String password) {
        if (!ensureConnected()) {
            return false;
        }
        
        Reg_info regInfo = new Reg_info();
        regInfo.setUsername(username);
        regInfo.setPassword(password);
        regInfo.setReg_status(0);
        
        encap_info info = new encap_info();
        info.set_type(5);
        info.set_reg_info(regInfo);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送聊天消息
    */
    public boolean sendChatMessage(String fromUser, String message, boolean isGroupChat, String targetId) {
        if (!ensureConnected()) {
            return false;
        }
        
        System.out.println("MessageSender - 发送消息 - 发送者: " + fromUser);
        Chat_info chatInfo = new Chat_info();
        chatInfo.setType(isGroupChat);
        chatInfo.setFrom_username(fromUser);
        chatInfo.setText(message);
        
        if (isGroupChat) {
            chatInfo.setGroup_id(Integer.parseInt(targetId));
        } else {
            chatInfo.setTo_username(targetId);
        }
        
        encap_info info = new encap_info();
        info.set_type(4);
        info.set_chat_info(chatInfo);
        
        return IOStream.writeMessage(socket, info);
    }

    /**
     * 新增一个专门用于发送小组消息的方法，逻辑更清晰
     * @param fromUser 发送者
     * @param message 消息内容
     * @param teamId 小组ID
     * @return 是否成功
     */
    public boolean sendTeamChatMessage(String fromUser, String message, String teamId) {
        System.out.println("发送小组消息");
        Chat_info chatInfo = new Chat_info();
        chatInfo.setType(true); // 小组消息表现为一种群聊消息
        chatInfo.setIsOrg(true); // <-- 关键：设置小组标志位
        chatInfo.setFrom_username(fromUser);
        chatInfo.setText(message);
        chatInfo.setGroup_id(Integer.parseInt(teamId)); // 使用 group_id 字段传递 teamId

        encap_info info = new encap_info();
        info.set_type(4); // 主类型仍然是聊天消息
        info.set_chat_info(chatInfo);

        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送创建群组请求
    */
    public boolean sendCreateGroupRequest(String groupName, List<String> members) {
        if (!ensureConnected()) {
            return false;
        }
        
        Group_info groupInfo = new Group_info();
        groupInfo.set_Group_name(groupName);
        groupInfo.setMembers(new ArrayList<>(members));
        System.out.println(members);//让我看看怎么个事
        groupInfo.setEstablish(true);
        groupInfo.setExist(true);
        
        encap_info info = new encap_info();
        info.set_type(1);
        info.set_group_info(groupInfo);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送更新群组请求
    */
    public boolean sendUpdateGroupRequest(int groupId, String groupName, List<String> members) {
        if (!ensureConnected()) {
            return false;
        }
        
        Group_info groupInfo = new Group_info();
        groupInfo.set_Group_id(groupId);
        groupInfo.set_Group_name(groupName);
        groupInfo.setMembers(new ArrayList<>(members));
        groupInfo.setEstablish(false);
        groupInfo.setExist(true);
        
        encap_info info = new encap_info();
        info.set_type(1);
        info.set_group_info(groupInfo);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送退出群组请求
    */
    public boolean sendLeaveGroupRequest(int groupId) {
        if (!ensureConnected()) {
            return false;
        }
        
        Group_info groupInfo = new Group_info();
        groupInfo.set_Group_id(groupId);
        groupInfo.setExist(false);
        
        encap_info info = new encap_info();
        info.set_type(1);
        info.set_group_info(groupInfo);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送登出请求
    */
    public boolean sendLogoutRequest() {
        if (!ensureConnected()) {
            return false;
        }
        
        encap_info info = new encap_info();
        info.set_type(2);
        
        return IOStream.writeMessage(socket, info);
    }
    
    /*
        发送断开连接通知
    */
    public boolean sendDisconnectNotification() { return sendLogoutRequest(); }

    /**
     * 获取当前Socket
     */
    public Socket getSocket() {
        return socket;
    }
    
    /**
     * 设置新的Socket
     */
    public void setSocket(Socket socket) {
        Socket previous = this.socket;
        this.socket = socket;
        if (previous != null && previous != socket) {
            IOStream.close(previous);
            FileTransferClient.release(previous);
        }
    }

    /**
     * 发送文件（私聊）
     * @param fromUser 发送者用户名
     * @param toUser 接收者用户名
     * @param file 要发送的文件
     * @param description 文件描述
     * @return 是否发送成功
     */
    public boolean sendPrivateFile(String fromUser, String toUser, File file, String description) {
        return ensureConnected() && FileTransferClient.forSocket(socket).send(fromUser,toUser,false,0,file,description);
    }
    
    /**
     * 发送群文件
     * @param fromUser 发送者用户名
     * @param groupId 群组ID
     * @param file 要发送的文件
     * @param description 文件描述
     * @return 是否发送成功
     */
    public boolean sendGroupFile(String fromUser, int groupId, File file, String description) {
        return ensureConnected() && FileTransferClient.forSocket(socket).send(fromUser,null,true,groupId,file,description);
    }
    
    /**
     * 发送私聊图片
     * @param fromUser 发送者用户名
     * @param toUser 接收者用户名
     * @param imageFile 图片文件
     * @param description 图片描述
     * @return 是否发送成功
     */
    public boolean sendPrivateImage(String fromUser, String toUser, File imageFile, String description) {
        return File_info.checkIsImage(imageFile.getName()) && sendPrivateFile(fromUser,toUser,imageFile,description);
    }
    
    /**
     * 发送群聊图片
     * @param fromUser 发送者用户名
     * @param groupId 群组ID
     * @param imageFile 图片文件
     * @param description 图片描述
     * @return 是否发送成功
     */
    public boolean sendGroupImage(String fromUser, int groupId, File imageFile, String description) {
        return File_info.checkIsImage(imageFile.getName()) && sendGroupFile(fromUser,groupId,imageFile,description);
    }
    
    /**
     * 发送语音通话消息
     * @param encapInfo 封装的语音通话信息
     * @return 是否发送成功
     */
    public boolean sendVoiceCallMessage(encap_info encapInfo) {
        if (!ensureConnected()) {
            return false;
        }

        // 确保消息类型正确
        if (encapInfo.get_type() != 8) {
            encapInfo.set_type(8);
        }

        return IOStream.writeMessage(socket, encapInfo);
    }

    public void sendOrgAckMessage(String fromUser,int groupId, int orgId) {
        Org_info orgInfo = new Org_info();
        orgInfo.setType(3);//同意邀请的信息
        orgInfo.setGroup_id(groupId);
        orgInfo.setOrg_id(orgId);
        orgInfo.setSuccess(true);
        orgInfo.setFromUser(fromUser);
        encap_info info = new encap_info();
        info.set_type(6);
        info.set_org_info(orgInfo);
        IOStream.writeMessage(socket, info);
    }
    public void sendOrgUserManageMessage(int orgID,int groupID, String fromUser,ArrayList<String> added,ArrayList<String> removed) {
        Org_info orgInfo = new Org_info();
        orgInfo.setType(4);
        orgInfo.setFromUser(fromUser);
        orgInfo.setGroup_id(groupID);
        orgInfo.setOrg_id(orgID);
        orgInfo.setAdded_people(added);
        orgInfo.setRemoved_people(removed);
        encap_info info = new encap_info();
        info.set_type(6);
        info.set_org_info(orgInfo);
        IOStream.writeMessage(socket, info);
    }
    public void sendEstablishOrgMessage(ArrayList<String> members, String fromUser, int groupID, String orgName) { // 添加一个 orgName 参数
        Org_info orgInfo = new Org_info();
        orgInfo.setType(1);
        orgInfo.setFromUser(fromUser);
        orgInfo.setGroup_id(groupID);
        orgInfo.setMembers(members);
        orgInfo.setOrg_name(orgName); // 设置小组名称
        encap_info info = new encap_info();
        info.set_type(6);
        info.set_org_info(orgInfo);
        IOStream.writeMessage(socket, info);
    }
}