
package controller;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import entity.Chat;
import entity.User;
import entity.User_Status;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import model.HibernateUtil;
import org.hibernate.Criteria;
import org.hibernate.Session;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;


@WebServlet(name = "LoadHomeData", urlPatterns = {"/LoadHomeData"})
public class LoadHomeData extends HttpServlet {

   @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {

        Gson gson = new Gson();

        JsonObject responseJson = new JsonObject();
        responseJson.addProperty("success", false);
        responseJson.addProperty("message", "Unable to process your request");

        try {

            Session session = HibernateUtil.getSessionFactory().openSession();

            //get user id from request
            String userId = request.getParameter("id");

            //get user object
            User user = (User) session.get(User.class, Integer.parseInt(userId));
            System.out.println(user.getMobile());

            //get user status = 1 (online)
            User_Status user_Status = (User_Status) session.get(User_Status.class, 1);

            //update user status
            user.setUser_Status(user_Status);
            session.update(user);

            //get Other Users
            Criteria criteria1 = session.createCriteria(User.class);
            criteria1.add(Restrictions.ne("id", user.getId()));
            List<User> otherUserList = criteria1.list();

            //get other user one ny one            
            JsonArray jsonChatArray = new JsonArray();
            for (User otherUsers : otherUserList) {

                //get last conversation
                Criteria criteria2 = session.createCriteria(Chat.class);
                criteria2.add(
                        Restrictions.or(
                                Restrictions.and(
                                        Restrictions.eq("from_user", user),
                                        Restrictions.eq("to_user", otherUsers)
                                ),
                                Restrictions.and(
                                        Restrictions.eq("from_user", otherUsers),
                                        Restrictions.eq("to_user", user)
                                )
                        )
                );
                criteria2.addOrder(Order.desc("id"));
                criteria2.setMaxResults(1);

                //create chat item json to send frontend Data
                JsonObject jsonChatItem = new JsonObject();
                jsonChatItem.addProperty("other_user_id", otherUsers.getId());
                jsonChatItem.addProperty("other_user_mobile", otherUsers.getMobile());
                jsonChatItem.addProperty("other_user_name", otherUsers.getFirst_name() + " " + otherUsers.getLast_name());
                jsonChatItem.addProperty("other_user_status", otherUsers.getUser_Status().getId()); //i=online, 2=offline
                

                //chekc avatar image
                String serverPath = request.getServletContext().getRealPath("");
                String otherUserAvatarPath = serverPath + File.separator + "AvatarImages" + File.separator + otherUsers.getMobile() + ".png";
                File otherUserAvatarImageFile = new File(otherUserAvatarPath);

                if (otherUserAvatarImageFile.exists()) {
                    //image found   
                    jsonChatItem.addProperty("avatar_image_found", true);
                } else {
                    //image not found
                    jsonChatItem.addProperty("avatar_image_found", false);
                    jsonChatItem.addProperty("other_user_avatar_letters", otherUsers.getFirst_name().charAt(0) + "" + otherUsers.getLast_name().charAt(0));

                }

                //get Chatlist
                List<Chat> dbChatList = criteria2.list();
                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy, MMM dd hh:mm");

                if (dbChatList.isEmpty()) {
                    //no chat  
                    jsonChatItem.addProperty("message", "Start New Conversataion");
                    jsonChatItem.addProperty("dateTime", dateFormat.format(user.getRegistered_date_time()));
                    jsonChatItem.addProperty("chat_status_id", "1"); //1 = seen,2 = unseen

                } else {
                    //found last chat
                    jsonChatItem.addProperty("message", dbChatList.get(0).getMessage());
                    jsonChatItem.addProperty("dateTime", dateFormat.format(dbChatList.get(0).getDate_time()));
                    jsonChatItem.addProperty("chat_status_id", dbChatList.get(0).getChat_Status().getId());

                }

                //otherUsers.setPassword(null);
                jsonChatArray.add(jsonChatItem);
            }

            //send users
            responseJson.addProperty("success", true);
            responseJson.addProperty("message", "Success");
            responseJson.add("jsonChatArray", gson.toJsonTree(jsonChatArray));

            session.beginTransaction().commit();
            session.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
        response.setContentType("application/json");
        response.getWriter().write(gson.toJson(responseJson));
    }
}
